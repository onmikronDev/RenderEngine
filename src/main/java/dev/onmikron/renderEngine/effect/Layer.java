package dev.onmikron.renderEngine.effect;

/** What of {@link RenderEffect#draw2D} is above what; within one, those that were turned on later. */
public enum Layer {
    /** Below the names of players. */
    BACK,
    MIDDLE,
    /** Above the names of players. */
    FRONT,
    /** The windows of the HUD. */
    HUD,
    /** Above the windows of the HUD too. */
    OVER_HUD,
    /** What the player picks from with the crosshair, above all of the above. */
    PICKING,
    /** Above menus and everything of the game too, and also shown without a world. */
    TOP,
    /** Nothing is drawn any more: for whoever needs the finished picture, such as a recording. Must not draw. */
    FINISHED
}
