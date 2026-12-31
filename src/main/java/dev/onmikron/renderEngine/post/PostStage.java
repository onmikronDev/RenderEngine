package dev.onmikron.renderEngine.post;

/**
 * When {@link dev.onmikron.renderEngine.effect.RenderEffect#post RenderEffect#post} gets the picture. A shader pack has only one that is finished, with the hand and all
 * effects in it, so with one the first two come then, in this order.
 */
public enum PostStage {
    /** Only the world is in it: what effects draw, such as ESP, stays as it is. */
    BEFORE_EFFECTS,
    /** Effects are in it too, but not the hand and the HUD. */
    AFTER_EFFECTS,
    /** Everything but the HUD and menus is in it, also the hand. The matrices of the world are not set any more. */
    AFTER_HAND
}
