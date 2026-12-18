package be.quodlibet.boxable.pivot.render;

/** The print order of pages when a pivot splits across and down. */
public enum PageOrder {

    /** All rows of one panel, then the next panel. The default. */
    DOWN_THEN_OVER,

    /** All panels for one block of rows, then the next block. */
    OVER_THEN_DOWN
}
