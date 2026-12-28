package be.quodlibet.boxable.pivot;

/** How many value combinations an axis shows. */
public enum Density {

    /** Only paths present in the data. */
    SPARSE,

    /** Every combination of observed values; empty cells are blank. */
    DENSE
}
