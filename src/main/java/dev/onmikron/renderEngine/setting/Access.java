package dev.onmikron.renderEngine.setting;

/** What the user lets the module menu show of a module, an option or a mode. */
public enum Access {
    SHOWN,
    /** Not listed, but it goes on working. */
    HIDDEN,
    /** Not listed and off. What the config says about it is kept until it is shown again. */
    DISABLED
}
