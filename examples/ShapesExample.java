package dev.onmikron.example;

import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.scene.Scene;
import dev.onmikron.renderEngine.scene.WorldPlane;
import dev.onmikron.renderEngine.scene.light.Light;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;

import java.util.Arrays;

/** The example of docs/SCENE.md: what there is for the world, side by side with its name below. Seen from the south. */
public final class ShapesExample extends RenderEffect {
    private static final double BETWEEN = 1.9D;
    private static final int BLUE = 0xFF7AA2F7;
    private static final int FILL = 0x607AA2F7;

    /** One of them, drawn around a place. */
    private interface Sample {
        void draw(Scene scene, double x, double y, double z);
    }

    private final ItemStack sword = new ItemStack(Items.diamond_sword);
    private final double x;
    private final double y;
    private final double z;

    /** In their middle, on the ground. */
    public ShapesExample(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public void draw3D(Scene scene) {
        this.show(scene, 0, 2, "box", (s, x, y, z) -> s.box(new AxisAlignedBB(x - 0.3D, y - 0.5D, z - 0.3D, x + 0.3D, y + 0.5D, z + 0.3D)).fill(FILL).outline(BLUE, 2.0F));
        this.show(scene, 1, 2, "cube", (s, x, y, z) -> s.cube(x, y, z, 0.8D).fill(FILL).outline(BLUE, 2.0F));
        this.show(scene, 2, 2, "ring", (s, x, y, z) -> s.ring(x, y - 0.3D, z, 0.6D).outline(BLUE, 3.0F).glow(12.0F));
        this.show(scene, 3, 2, "line", (s, x, y, z) -> s.line(x - 0.5D, y - 0.4D, z, x + 0.5D, y + 0.4D, z).outline(BLUE, 3.0F));
        this.show(scene, 4, 2, "path", (s, x, y, z) -> s.path(Arrays.asList(new Vec3(x - 0.6D, y - 0.3D, z), new Vec3(x - 0.2D, y + 0.4D, z),
                new Vec3(x + 0.2D, y - 0.3D, z), new Vec3(x + 0.6D, y + 0.4D, z))).outline(BLUE, 3.0F));
        this.show(scene, 5, 2, "quad", (s, x, y, z) -> s.quad(new Vec3(x - 0.6D, y - 0.4D, z), new Vec3(x + 0.4D, y - 0.4D, z),
                new Vec3(x + 0.6D, y + 0.4D, z), new Vec3(x - 0.4D, y + 0.4D, z)).fill(FILL).outline(BLUE, 2.0F));

        this.show(scene, 0, 1, "Light.STAR", (s, x, y, z) -> s.light(Light.STAR, x, y, z, 0.7D).colors(0xFFFFFF, BLUE));
        this.show(scene, 1, 1, "Light.RING", (s, x, y, z) -> s.light(Light.RING, x, y, z, 0.7D).colors(BLUE, 0xB070FF));
        this.show(scene, 2, 1, "Light.CIRCLE", (s, x, y, z) -> s.light(Light.CIRCLE, x, y, z, 0.7D).colors(BLUE, 0xB070FF));
        this.show(scene, 3, 1, "Light.BUBBLE", (s, x, y, z) -> s.light(Light.BUBBLE, x, y, z, 0.7D).colors(BLUE, 0xB070FF));
        this.show(scene, 4, 1, "Light.FLASH", (s, x, y, z) -> s.light(Light.FLASH, x, y, z, 0.7D).colors(0xFFFFFF, BLUE).age(0.2F));
        this.show(scene, 5, 1, "shader", (s, x, y, z) -> s.shader("example/portal.fsh", x, y, z, 0.6D).set("uPower", 1.0F));

        this.show(scene, 0, 0, "text", (s, x, y, z) -> s.text("KO!", x, y, z, 0.6D).color(BLUE).shadow(0xFF101218, 0.04F));
        this.show(scene, 1, 0, "item", (s, x, y, z) -> s.item(this.sword, x, y, z, 1.0D));
        this.show(scene, 2, 0, "block", (s, x, y, z) -> s.block(Blocks.diamond_block.getDefaultState(), x, y - 0.25D, z, 0.6D).turned(30.0F));
        this.show(scene, 3, 0, "item.color", (s, x, y, z) -> s.item(this.sword, x, y, z, 1.0D).color(BLUE));
        this.show(scene, 4, 0, "group", (s, x, y, z) -> s.group(x, y, z, 0.9D, () -> {
            s.block(Blocks.gold_block.getDefaultState(), x, y - 0.4D, z, 0.45D);
            s.item(this.sword, x, y + 0.3D, z, 0.7D);
        }));
        this.show(scene, 5, 0, "text.facing", (s, x, y, z) -> s.text("KO!", x, y, z, 0.6D).color(BLUE).facing(WorldPlane.fromRotation(40.0F, 0.0F)));
    }

    private void show(Scene scene, int column, int row, String name, Sample sample) {
        double at = this.x + (column - 2.5D) * BETWEEN;
        double high = this.y + 0.9D + row * 1.6D;
        sample.draw(scene, at, high, this.z);
        scene.text(name, at, high - 0.75D, this.z, 0.2D);
    }
}
