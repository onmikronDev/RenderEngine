package dev.onmikron.renderEngine.anim;

import dev.onmikron.renderEngine.style.RenderStyle;
import net.optifine.expr.ExpressionParser;
import net.optifine.expr.ExpressionType;
import net.optifine.expr.IExpression;
import net.optifine.expr.IExpressionFloat;
import net.optifine.expr.ParseException;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * A number that is worked out anew whenever it is asked for: {@code Formula.of("1 + sin(time * 3) * 0.2").get()}. Knows what
 * OptiFine's formulas for models and shader packs know, such as {@code sin, min, clamp, if, random}. {@code time} is in seconds
 * and follows the animation speed. Client thread.
 */
public final class Formula {
    /** Seconds until the time begins anew, so that it stays exact as a float. A whole number of turns of a sine. */
    private static final double ROUND = 2.0D * Math.PI * 500.0D;
    private static final Map<String, Formula> KNOWN = new HashMap<>();

    private final IExpressionFloat formula;
    private final Map<String, Float> values;

    private Formula(String text, Map<String, Float> values) {
        this.values = values;
        try {
            // OptiFine has a time of its own, in ticks.
            this.formula = new ExpressionParser(this::find).parseFloat(text.replaceAll("\\btime\\b", "seconds"));
        } catch (ParseException e) {
            throw new IllegalArgumentException("\"" + text + "\": " + e.getMessage(), e);
        } catch (NullPointerException e) {
            throw new IllegalArgumentException("\"" + text + "\" is no formula", e);
        }
    }

    /** The same one for the same text, so it can be written where it is needed. */
    public static Formula of(String text) {
        return KNOWN.computeIfAbsent(text, unknown -> new Formula(unknown, Collections.emptyMap()));
    }

    /** One that also knows these by their names. They may change until it is asked, but no name may be added. */
    public static Formula of(String text, Map<String, Float> values) {
        return new Formula(text, values);
    }

    public float get() {
        float value = this.formula.eval();
        return Float.isFinite(value) ? value : 0.0F;
    }

    private IExpression find(String name) {
        if (name.equals("seconds")) {
            return variable(() -> (float) (RenderStyle.nanos() / 1.0E9D % ROUND));
        }
        return this.values.containsKey(name) ? variable(() -> this.values.get(name)) : null;
    }

    private interface Value {
        float get();
    }

    private static IExpressionFloat variable(Value value) {
        return new IExpressionFloat() {
            @Override
            public float eval() {
                return value.get();
            }

            @Override
            public ExpressionType getExpressionType() {
                return ExpressionType.FLOAT;
            }
        };
    }
}
