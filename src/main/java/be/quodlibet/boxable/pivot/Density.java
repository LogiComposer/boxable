package be.quodlibet.boxable.pivot;

/**
 * Whether an axis renders only the paths present in the data, or the full
 * cartesian product of the values observed at each of its levels.
 */
public enum Density {

    /** Only the paths actually present in the data. */
    SPARSE,

    /** Every combination of the observed values, with empty intersections rendered blank. */
    DENSE
}
