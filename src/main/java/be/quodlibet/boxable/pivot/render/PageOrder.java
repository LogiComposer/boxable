package be.quodlibet.boxable.pivot.render;

/**
 * The order in which the pages of a pivot are printed when it is split both
 * across, into column panels, and down, into blocks of rows.
 * <p>
 * Either order prints the same pages; only their sequence differs. With a
 * single panel, or rows that fit one page, both orders are identical.
 */
public enum PageOrder {

    /**
     * Every row of the first panel, then every row of the next panel. Each
     * column group reads as one unbroken run, and a panel may start below the
     * previous one on the same page. This is the default, matching Excel.
     */
    DOWN_THEN_OVER,

    /**
     * Every panel for the first block of rows, then every panel for the next
     * block. A row's figures across all column groups sit on consecutive
     * pages. Every page starts a new table at the top of the page.
     */
    OVER_THEN_DOWN
}
