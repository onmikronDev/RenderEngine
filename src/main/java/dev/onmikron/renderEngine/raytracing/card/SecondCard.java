package dev.onmikron.renderEngine.raytracing.card;

import dev.onmikron.renderEngine.measure.Costs;
import dev.onmikron.renderEngine.raytracing.pass.PassClock;
import dev.onmikron.renderEngine.raytracing.pass.Shot;
import dev.onmikron.renderEngine.raytracing.pass.Target;
import dev.onmikron.renderEngine.raytracing.pass.Tracer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.BufferUtils;
import org.lwjgl.PointerBuffer;
import org.lwjgl.egl.EGL;
import org.lwjgl.egl.EXTDeviceEnumeration;
import org.lwjgl.egl.EXTPlatformBase;
import org.lwjgl.egl.EXTPlatformDevice;
import org.lwjgl.opengl.EXTMemoryObject;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL21C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.opengl.GL44C;
import org.lwjgl.opengl.GL45C;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.lwjgl.egl.EGL15.*;

/**
 * Runs a {@link Tracer} on a graphics card that the game does not use, in a thread and a context of its own. Cards share
 * no pictures, so the screen goes there and light, reflections and clouds come back through memory. The game never waits for
 * it: it goes on with the last ones until the next one is there, some frames later.
 * <p>
 * The way there and back takes about as long as the rays do. So up to three {@link Job}s are under way at once: one is
 * on its way there, one is being made and one is on its way back.
 * <p>
 * Only where there is EGL, which means Linux.
 */
public final class SecondCard {
    private static final Logger LOGGER = LogManager.getLogger("RenderEngine/Visuals");
    private static final int KEEP_MAPPED = GL44C.GL_MAP_PERSISTENT_BIT | GL44C.GL_MAP_COHERENT_BIT;
    private static final int MAX_DEVICES = 16;
    /** Three under way, and the one that is shown, whose depth is still needed. */
    public static final int JOBS = 4;
    /** One comes back while the next is made. */
    private static final int BACKS = 2;
    /** One core alone is slower than the way between card and memory. */
    private static final int COPIERS = 4;

    public enum State { STARTING, READY, FAILED }

    /** A buffer of the graphics card that the program can always reach, from every thread. */
    private static final class Mapped {
        private final int id = GL45C.glCreateBuffers();
        private final ByteBuffer bytes;

        private Mapped(long size, int access) {
            GL45C.glNamedBufferStorage(this.id, size, access | KEEP_MAPPED);
            this.bytes = GL45C.glMapNamedBufferRange(this.id, 0L, size, access | KEEP_MAPPED);
            if (this.bytes == null) {
                throw new IllegalStateException("No memory for pictures");
            }
        }

        private void delete() {
            GL15C.glDeleteBuffers(this.id);
        }
    }

    /** One picture of the screen, and what the other card makes of it. */
    public static final class Job {
        public final int index;
        public final Shot shot = new Shot();
        /** Depth, and then colors. */
        private Mapped screen;
        private Mapped arrived;
        private long fence;
        private long sentNanos;
        private volatile boolean done;

        private Job(int index) {
            this.index = index;
        }
    }

    /** Sent and there, for the other thread to begin with. */
    private final BlockingQueue<Job> ready = new LinkedBlockingQueue<>();
    private final Thread thread;
    private final byte[] gameCard;
    private volatile State state = State.STARTING;
    private volatile String name = "";
    private volatile boolean stopped;
    /** When the other card began with what it is making, or 0. */
    private volatile long beganNanos;
    /** How long it is busy with one. */
    private volatile float busyMillis;

    // Of the game's thread and context
    private final Shot size = new Shot();
    private final Job[] jobs = new Job[JOBS];
    private final ArrayDeque<Job> free = new ArrayDeque<>();
    /** In the order they were sent. */
    private final ArrayDeque<Job> underWay = new ArrayDeque<>();
    private final Target[] pictures = new Target[Tracer.PICTURES];
    /** The one whose screen is still on its way into memory. */
    private Job leaving;
    private Job shown;
    private float leavingMillis;
    private float ageMillis;
    private float betweenMillis;
    private long arrivedNanos;

    /**
     * GL32C#glDeleteSync, asked directly: ports of the game to LWJGL 3 may bring an older GL32C of their own, whose native
     * method newer versions of LWJGL do not have.
     */
    private static void forget(long fence) {
        JNI.callPV(fence, GL.getCapabilities().glDeleteSync);
    }

    /** On the game's thread. */
    public SecondCard() {
        this.gameCard = cardOfContext();
        this.thread = new Thread(this::work, "RenderEngine second graphics card");
        this.thread.setDaemon(true);
        this.thread.start();
    }

    private static byte[] cardOfContext() {
        byte[] id = new byte[16];
        if (GL.getCapabilities().GL_EXT_memory_object) {
            ByteBuffer buffer = BufferUtils.createByteBuffer(16);
            EXTMemoryObject.glGetUnsignedBytei_vEXT(EXTMemoryObject.GL_DEVICE_UUID_EXT, 0, buffer);
            buffer.get(id);
        }
        return id;
    }

    public State getState() {
        return this.state;
    }

    public String getName() {
        return this.name;
    }

    /** How old the pictures are when they arrive. */
    public float getAge() {
        return this.ageMillis;
    }

    public float getPicturesPerSecond() {
        return this.betweenMillis > 0.0F ? 1000.0F / this.betweenMillis : 0.0F;
    }

    private static float follow(float average, long nanos) {
        float millis = nanos / 1.0E6F;
        return average == 0.0F ? millis : average + (millis - average) * 0.05F;
    }

    // ---------------------------------------------------------------- the game's side

    private static int widthOf(Shot shot, int which) {
        return which == Tracer.CLOUDS || which == Tracer.LIGHT ? shot.skyWidth : shot.width;
    }

    private static int heightOf(Shot shot, int which) {
        return which == Tracer.CLOUDS || which == Tracer.LIGHT ? shot.skyHeight : shot.height;
    }

    /** Whether there is room for it. */
    private static boolean has(Shot shot, int which) {
        return which != Tracer.OWN || shot.hasOwn;
    }

    /** Bytes of one of the pictures, which are in memory one after the other. */
    private static int bytes(Shot shot, int which) {
        return has(shot, which) ? widthOf(shot, which) * heightOf(shot, which) * 8 : 0;
    }

    private static int start(Shot shot, int which) {
        int start = 0;
        for (int i = 0; i < which; i++) {
            start += bytes(shot, i);
        }
        return start;
    }

    private static boolean isMade(Shot shot, int which) {
        switch (which) {
            case Tracer.CLOUDS:
                return shot.clouds != null;
            case Tracer.SHADOWS:
                return shot.shadows != null;
            case Tracer.REFLECTIONS:
                return shot.reflections != null;
            case Tracer.LIGHT:
                return shot.light != null;
            default:
                return !shot.own.isEmpty();
        }
    }

    /** @return what to fill and {@link #send} for the next shot, in the size of this one, or null if it is not time for one */
    public Job next(Shot next) {
        if (this.state != State.READY || this.leaving != null || !this.ready.isEmpty()) {
            return null;
        }
        if (this.pictures[0] == null || !this.size.hasSizeOf(next)) {
            if (!this.underWay.isEmpty()) {
                return null;
            }
            makePictures(next);
        }
        // Not earlier than it gets there in time: what waits for its turn only grows old.
        long began = this.beganNanos;
        if (began != 0L && (System.nanoTime() - began) / 1.0E6F < this.busyMillis - this.leavingMillis) {
            return null;
        }
        return this.free.poll();
    }

    private void makePictures(Shot next) {
        deletePictures();
        this.size.copyFrame(next);
        for (int i = 0; i < JOBS; i++) {
            Job job = new Job(i);
            job.screen = new Mapped(next.innerWidth() * next.innerHeight() * 8L, GL30C.GL_MAP_READ_BIT);
            job.arrived = new Mapped(start(next, Tracer.PICTURES), GL30C.GL_MAP_WRITE_BIT);
            this.jobs[i] = job;
            this.free.add(job);
        }
        for (int which = 0; which < Tracer.PICTURES; which++) {
            this.pictures[which] = has(next, which) ? new Target(widthOf(next, which), heightOf(next, which), GL30C.GL_RGBA16F) : null;
        }
    }

    /** Sends it off, with depth and colors of the screen in its size without the border. */
    public void send(Job job, Target screen) {
        GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, screen.framebuffer);
        GL15C.glBindBuffer(GL21C.GL_PIXEL_PACK_BUFFER, job.screen.id);
        GL11C.glPixelStorei(GL11C.GL_PACK_ROW_LENGTH, 0);
        GL11C.glPixelStorei(GL11C.GL_PACK_ALIGNMENT, 4);
        GL45C.glNamedFramebufferReadBuffer(screen.framebuffer, GL30C.GL_COLOR_ATTACHMENT0);
        GL11C.glReadPixels(0, 0, screen.width, screen.height, GL11C.GL_RED, GL11C.GL_FLOAT, 0L);
        GL45C.glNamedFramebufferReadBuffer(screen.framebuffer, GL30C.GL_COLOR_ATTACHMENT1);
        GL11C.glReadPixels(0, 0, screen.width, screen.height, GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, screen.width * screen.height * 4L);
        GL15C.glBindBuffer(GL21C.GL_PIXEL_PACK_BUFFER, 0);
        job.fence = GL32C.glFenceSync(GL32C.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
        GL11C.glFlush();
        job.sentNanos = System.nanoTime();
        job.done = false;
        this.leaving = job;
    }

    /** Every frame: passes on what has left, and takes what has arrived. */
    public void update() {
        if (this.leaving != null) {
            int status = GL32C.glClientWaitSync(this.leaving.fence, 0, 0L);
            if (status == GL32C.GL_ALREADY_SIGNALED || status == GL32C.GL_CONDITION_SATISFIED) {
                forget(this.leaving.fence);
                this.leavingMillis = follow(this.leavingMillis, System.nanoTime() - this.leaving.sentNanos);
                this.underWay.add(this.leaving);
                this.ready.add(this.leaving);
                this.leaving = null;
            }
        }
        Job newest = null;
        while (!this.underWay.isEmpty() && this.underWay.peek().done) {
            if (newest != null) {
                this.free.add(newest);
            }
            newest = this.underWay.remove();
        }
        if (newest != null) {
            take(newest);
        }
    }

    private void take(Job job) {
        GL15C.glBindBuffer(GL21C.GL_PIXEL_UNPACK_BUFFER, job.arrived.id);
        GL11C.glPixelStorei(GL11C.GL_UNPACK_ROW_LENGTH, 0);
        for (int which = 0; which < Tracer.PICTURES; which++) {
            if (isMade(job.shot, which)) {
                GL45C.glTextureSubImage2D(this.pictures[which].texture(), 0, 0, 0, widthOf(job.shot, which), heightOf(job.shot, which),
                        GL11C.GL_RGBA, GL30C.GL_HALF_FLOAT, start(job.shot, which));
            }
        }
        GL15C.glBindBuffer(GL21C.GL_PIXEL_UNPACK_BUFFER, 0);
        if (this.shown != null) {
            this.free.add(this.shown);
        }
        this.shown = job;
        long now = System.nanoTime();
        this.ageMillis = follow(this.ageMillis, now - job.sentNanos);
        if (this.arrivedNanos != 0L) {
            this.betweenMillis = follow(this.betweenMillis, now - this.arrivedNanos);
        }
        this.arrivedNanos = now;
    }

    /** The one whose pictures are there, or null. */
    public Job shown() {
        return this.shown;
    }

    public int texture(int which) {
        return this.pictures[which].texture();
    }

    private void deletePictures() {
        if (this.pictures[0] == null) {
            return;
        }
        for (int which = 0; which < Tracer.PICTURES; which++) {
            if (this.pictures[which] != null) {
                this.pictures[which].delete();
                this.pictures[which] = null;
            }
        }
        for (Job job : this.jobs) {
            job.screen.delete();
            job.arrived.delete();
        }
        this.free.clear();
        this.shown = null;
    }

    /** Waits for the other thread, which may be writing into memory that goes away here. */
    public void stop() {
        this.stopped = true;
        try {
            this.thread.join(3000L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (this.leaving != null) {
            forget(this.leaving.fence);
        }
        if (!this.thread.isAlive()) {
            deletePictures();
        }
    }

    // ---------------------------------------------------------------- the other card's side

    private void work() {
        long display = 0L;
        long context = 0L;
        try {
            PointerBuffer devices = BufferUtils.createPointerBuffer(MAX_DEVICES);
            IntBuffer count = BufferUtils.createIntBuffer(1);
            EGL.getFunctionProvider();
            if (!EXTDeviceEnumeration.eglQueryDevicesEXT(devices, count)) {
                throw new IllegalStateException("The driver does not list its cards");
            }
            for (int i = 0; i < count.get(0) && context == 0L; i++) {
                display = EXTPlatformBase.eglGetPlatformDisplayEXT(EXTPlatformDevice.EGL_PLATFORM_DEVICE_EXT, devices.get(i), (IntBuffer) null);
                context = open(display);
            }
            if (context == 0L) {
                this.name = "There is no other card that can do it";
                this.state = State.FAILED;
                return;
            }
            LOGGER.info("Shadows, reflections and clouds are made on a second card: {}", this.name);
            this.state = State.READY;
            run();
        } catch (Throwable e) {
            LOGGER.warn("The second graphics card cannot be used", e);
            this.name = "It cannot be used here, the game's log says why";
            this.state = State.FAILED;
        } finally {
            if (context != 0L) {
                eglMakeCurrent(display, 0L, 0L, 0L);
                eglDestroyContext(display, context);
                GL.setCapabilities(null);
            }
        }
    }

    /** @return the context, which is current then, or 0 if it is the game's card or none */
    private long open(long display) {
        int[] major = new int[1];
        int[] minor = new int[1];
        if (display == 0L || !eglInitialize(display, major, minor)) {
            LOGGER.info("A card without a display of its own is left out");
            return 0L;
        }
        EGL.createDisplayCapabilities(display, major[0], minor[0]);
        eglBindAPI(EGL_OPENGL_API);
        PointerBuffer config = BufferUtils.createPointerBuffer(1);
        int[] found = new int[1];
        eglChooseConfig(display, new int[]{EGL_SURFACE_TYPE, EGL_PBUFFER_BIT, EGL_RENDERABLE_TYPE, EGL_OPENGL_BIT, EGL_NONE}, config, found);
        if (found[0] == 0) {
            LOGGER.info("A card without OpenGL is left out");
            return 0L;
        }
        long context = eglCreateContext(display, config.get(0), 0L, new int[]{EGL_CONTEXT_MAJOR_VERSION, 4, EGL_CONTEXT_MINOR_VERSION, 5,
                EGL_CONTEXT_OPENGL_PROFILE_MASK, EGL_CONTEXT_OPENGL_CORE_PROFILE_BIT, EGL_NONE});
        if (context == 0L) {
            LOGGER.info("A card without OpenGL 4.5 is left out, error {}", eglGetError());
            return 0L;
        }
        if (eglMakeCurrent(display, 0L, 0L, context)) {
            GL.createCapabilities();
            String card = String.valueOf(GL11C.glGetString(GL11C.GL_RENDERER));
            String lower = card.toLowerCase(Locale.ROOT);
            if (!Arrays.equals(cardOfContext(), this.gameCard) && !lower.contains("llvmpipe") && !lower.contains("softpipe")) {
                this.name = card.replace("/PCIe/SSE2", "");
                return context;
            }
            LOGGER.info("{} is left out: {}", card, Arrays.equals(cardOfContext(), this.gameCard) ? "the game runs on it" : "it is no real card");
            GL.setCapabilities(null);
            eglMakeCurrent(display, 0L, 0L, 0L);
        } else {
            LOGGER.info("A card is left out whose context cannot be used, error {}", eglGetError());
        }
        eglDestroyContext(display, context);
        return 0L;
    }

    private void run() throws InterruptedException, ExecutionException {
        ExecutorService copier = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "RenderEngine second graphics card, back");
            thread.setDaemon(true);
            return thread;
        });
        try {
            work(copier);
        } finally {
            // It writes into memory that goes away after this.
            copier.shutdown();
            copier.awaitTermination(2L, TimeUnit.SECONDS);
        }
    }

    private void work(ExecutorService copier) throws InterruptedException, ExecutionException {
        PassClock clock = new PassClock();
        Tracer tracer = new Tracer(clock);
        Shot size = new Shot();
        Mapped up = null;
        Mapped[] back = new Mapped[BACKS];
        Future<?>[] copies = new Future<?>[BACKS];
        int turn = 0;
        int depth = 0;
        int picture = 0;
        int framebuffer = GL45C.glCreateFramebuffers();
        while (!this.stopped) {
            Job job = this.ready.poll(50L, TimeUnit.MILLISECONDS);
            if (job == null) {
                continue;
            }
            long begin = System.nanoTime();
            this.beganNanos = begin;
            Shot shot = job.shot;
            int width = shot.innerWidth();
            int height = shot.innerHeight();
            int pixels = width * height;
            if (up == null || !size.hasSizeOf(shot)) {
                if (up != null) {
                    up.delete();
                    GL11C.glDeleteTextures(new int[]{depth, picture});
                }
                size.copyFrame(shot);
                up = new Mapped(pixels * 8L, GL30C.GL_MAP_WRITE_BIT);
                for (int i = 0; i < BACKS; i++) {
                    if (back[i] != null) {
                        waitFor(copies[i]);
                        back[i].delete();
                    }
                    back[i] = new Mapped(start(shot, Tracer.PICTURES), GL30C.GL_MAP_READ_BIT);
                }
                depth = Target.picture(width, height, GL30C.GL_R32F, GL11C.GL_NEAREST);
                picture = Target.picture(width, height, GL11C.GL_RGBA8, GL11C.GL_LINEAR);
            }
            copy(job.screen.bytes, up.bytes, 0, pixels * 8);
            GL15C.glBindBuffer(GL21C.GL_PIXEL_UNPACK_BUFFER, up.id);
            GL45C.glTextureSubImage2D(depth, 0, 0, 0, width, height, GL11C.GL_RED, GL11C.GL_FLOAT, 0L);
            GL45C.glTextureSubImage2D(picture, 0, 0, 0, width, height, GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, pixels * 4L);
            tracer.run(shot, depth, picture);

            turn = (turn + 1) % BACKS;
            waitFor(copies[turn]);
            Mapped down = back[turn];
            GL30C.glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, framebuffer);
            GL15C.glBindBuffer(GL21C.GL_PIXEL_PACK_BUFFER, down.id);
            for (int which = 0; which < Tracer.PICTURES; which++) {
                if (isMade(shot, which)) {
                    GL45C.glNamedFramebufferTexture(framebuffer, GL30C.GL_COLOR_ATTACHMENT0, tracer.texture(which), 0);
                    GL11C.glReadPixels(0, 0, widthOf(shot, which), heightOf(shot, which), GL11C.GL_RGBA, GL30C.GL_HALF_FLOAT, start(shot, which));
                }
            }
            GL15C.glBindBuffer(GL21C.GL_PIXEL_PACK_BUFFER, 0);
            GL11C.glFinish();
            Map<String, Long> nanos = clock.read();
            if (!nanos.isEmpty()) {
                Costs.secondCard(nanos);
            }
            copies[turn] = copier.submit(() -> {
                for (int which = 0; which < Tracer.PICTURES; which++) {
                    if (isMade(shot, which)) {
                        copy(down.bytes, job.arrived.bytes, start(shot, which), bytes(shot, which));
                    }
                }
                job.done = true;
            });
            this.busyMillis = follow(this.busyMillis, System.nanoTime() - begin);
            this.beganNanos = 0L;
        }
        tracer.delete();
    }

    private static void waitFor(Future<?> copy) throws InterruptedException, ExecutionException {
        if (copy != null) {
            copy.get();
        }
    }

    /** The same part of both, on several cores. */
    private static void copy(ByteBuffer from, ByteBuffer to, int start, int length) {
        long source = MemoryUtil.memAddress0(from) + start;
        long target = MemoryUtil.memAddress0(to) + start;
        int part = (length / COPIERS + 63) & ~63;
        IntStream.range(0, COPIERS).parallel().forEach(i -> {
            int at = i * part;
            if (at < length) {
                MemoryUtil.memCopy(source + at, target + at, Math.min(part, length - at));
            }
        });
    }
}
