package be.quodlibet.boxable.pivot.style;

/**
 * What a matching row group rule colors.
 */
public enum RowGroupScope {

    /**
     * Only the group's own label column: the cell at the rule's level in every
     * row of the group, including the blank cells below the label, so the
     * label reads as one colored block running down the group.
     */
    LABEL,

    /**
     * The whole band of rows: the group's label column, every deeper label
     * column, and every data cell in the group's rows. Label columns above the
     * rule's level are left alone, since they span other groups too.
     */
    BAND
}
