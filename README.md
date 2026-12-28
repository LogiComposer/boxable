# Boxable - Java PDF Table Library

Boxable is a powerful and flexible Java library for creating professional tables in PDF documents. Built on top of [Apache PDFBox](https://pdfbox.apache.org/), it provides an intuitive API for developers to generate complex tables with rich formatting, styling, and content options.

## Key Benefits

- 🚀 **Easy to Use**: Simple, intuitive API that gets you started quickly
- 🎨 **Rich Styling**: Support for colors, fonts, borders, alignment, and more
- 📊 **Flexible Data Sources**: Import from CSV, Lists, or build tables programmatically
- 🖼️ **Multimedia Support**: Embed images and HTML content in cells
- 📱 **Multi-page**: Automatic page breaks and multi-page table support
- ⚡ **High Performance**: Optimized for large datasets and complex layouts
- 🔧 **Highly Configurable**: Extensive customization options for professional output

## Features

### Core Table Features
- ✅ Create tables from scratch with full programmatic control
- ✅ Import CSV data directly into PDF tables
- ✅ Convert Java Lists into formatted tables
- ✅ Multi-page table support with automatic page breaks
- ✅ Header rows that repeat on each page

### Rich Content Support
- ✅ **HTML Tags**: Support for `<p>`, `<i>`, `<b>`, `<br>`, `<ul>`, `<ol>`, `<li>` tags
- ✅ **Images**: Embed images inside cells with scaling support
- ✅ **Hyperlinks**: Clickable URLs in cell content
- ✅ **Unicode**: Full Unicode text support including special characters

### Advanced Styling
- ✅ **Text Alignment**: Horizontal (left, center, right) and vertical alignment
- ✅ **Fonts**: Support for built-in and custom fonts
- ✅ **Colors**: Background fills and text colors
- ✅ **Borders**: Customizable border styles and colors
- ✅ **Text Effects**: Underline, bold, italic, and text rotation (90 degrees)
- ✅ **Cell Padding**: Configurable cell padding and spacing

## Installation

### Maven
```xml
<dependency>
    <groupId>com.logi.composer</groupId>
    <artifactId>boxable</artifactId>
    <version>1.8.0</version>
</dependency>
```

### Gradle
```gradle
implementation 'com.logi.composer:boxable:1.8.0'
```

### SBT
```scala
libraryDependencies += "com.logi.composer" % "boxable" % "1.8.0"
```

### Required Dependencies

Boxable requires the following dependencies which will be automatically included:
- **Apache PDFBox 3.0.2+**: Core PDF manipulation library
- **Apache Commons CSV 1.9.0+**: For CSV data parsing
- **SLF4J API 1.7.36+**: For logging

## Quick Start Guide

Here's a complete example that creates a PDF with a simple table:

```java
import be.quodlibet.boxable.BaseTable;
import be.quodlibet.boxable.Cell;
import be.quodlibet.boxable.Row;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import java.awt.Color;
import java.io.IOException;

public class BoxableQuickStart {
    public static void main(String[] args) throws IOException {
        // Create a new PDF document
        PDDocument document = new PDDocument();
        PDPage page = new PDPage(PDRectangle.A4);
        document.addPage(page);
        
        // Set up table parameters
        float margin = 50;
        float yStartNewPage = page.getMediaBox().getHeight() - (2 * margin);
        float tableWidth = page.getMediaBox().getWidth() - (2 * margin);
        float bottomMargin = 70;
        
        // Create the table
        BaseTable table = new BaseTable(yStartNewPage, yStartNewPage, bottomMargin, 
                                      tableWidth, margin, document, page, true, true);
        
        // Create header row
        Row<PDPage> headerRow = table.createRow(20f);
        Cell<PDPage> cell = headerRow.createCell(25, "Name");
        cell.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD));
        cell.setFillColor(Color.LIGHT_GRAY);
        
        cell = headerRow.createCell(25, "Age");
        cell.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD));
        cell.setFillColor(Color.LIGHT_GRAY);
        
        cell = headerRow.createCell(50, "Email");
        cell.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD));
        cell.setFillColor(Color.LIGHT_GRAY);
        
        table.addHeaderRow(headerRow);
        
        // Add data rows
        String[][] data = {
            {"John Doe", "30", "john.doe@example.com"},
            {"Jane Smith", "25", "jane.smith@example.com"},
            {"Bob Johnson", "35", "bob.johnson@example.com"}
        };
        
        for (String[] rowData : data) {
            Row<PDPage> dataRow = table.createRow(15f);
            dataRow.createCell(25, rowData[0]);
            dataRow.createCell(25, rowData[1]);
            dataRow.createCell(50, rowData[2]);
        }
        
        // Draw the table
        table.draw();
        
        // Save the document
        document.save("quick-start-example.pdf");
        document.close();
        
        System.out.println("PDF created successfully!");
    }
}
```


## Core Concepts

Understanding the key classes and their relationships will help you use Boxable effectively:

### Key Classes

- **`BaseTable`**: The main table class that handles layout, page management, and rendering
- **`Row<T>`**: Represents a table row containing multiple cells
- **`Cell<T>`**: Individual table cells with content, styling, and formatting options
- **`DataTable`**: Utility class for importing CSV data and Lists into tables
- **`Paragraph`**: Text formatting and layout within cells, supports HTML tags

### Table Hierarchy
```
PDDocument
├── PDPage(s)
    └── BaseTable
        ├── HeaderRows (optional, repeat on each page)
        └── DataRows
            └── Cell(s)
                └── Content (text, images, paragraphs)
```

### Constructor Parameters Explained

The `BaseTable` constructor requires several important parameters:

```java
BaseTable(float yStart, float yStartNewPage, float bottomMargin, 
          float tableWidth, float margin, PDDocument document, 
          PDPage currentPage, boolean drawLines, boolean drawContent)
```

- **`yStart`**: Y-coordinate where the table starts on the first page
- **`yStartNewPage`**: Y-coordinate where the table starts on subsequent pages
- **`bottomMargin`**: Minimum margin from the bottom of the page
- **`tableWidth`**: Total width of the table in points
- **`margin`**: Left margin from the page edge
- **`document`**: The PDDocument instance
- **`currentPage`**: The PDPage where the table begins
- **`drawLines`**: Whether to draw cell borders (true/false)
- **`drawContent`**: Whether to draw cell content (true/false, useful for testing layouts)

### Debug Mode

Enable debug information for troubleshooting:

```java
// Enable border drawing to see cell boundaries
BaseTable table = new BaseTable(yStart, yStartNewPage, bottomMargin, tableWidth, 
                               margin, document, page, true, true);

// Use different colors for debugging
cell.setFillColor(Color.YELLOW); // Temporary debug color
cell.setBorderStyle(new LineStyle(Color.RED, 2)); // Visible borders
```

## Pivot / Crosstab Reports

`be.quodlibet.boxable.pivot` renders pre-aggregated crosstabs: data grouped on two
axes at once, with several measures at each intersection. Because the column axis is
a hierarchy, such a table grows sideways fast, so a pivot that does not fit the page
is emitted as several report tables, each repeating the row header columns.

`PivotTable` is **not** a subclass of `Table`. It composes ordinary rows and cells
onto plain `BaseTable` instances, so it reuses the existing drawing pipeline and
changes nothing in the core library.

### Describing the data

A `PivotSchema` says which fields form each axis and which measures to show. Density
is chosen per axis: expand a low cardinality axis to every combination, and leave a
high cardinality one sparse.

```java
PivotSchema schema = PivotSchema.builder()
        .rowField("status", "Status")
        .rowField("region", "Region")
        .columnField("product", "Product")
        .columnField("salesperson", "Salesperson")
        .columnField("order_id", "Order")
        .measure(PivotMeasure.of("units_sold", "Units", Aggregation.SUM)
                .format(Formatters.integer()))
        .measure(PivotMeasure.of("total_revenue", "Revenue", Aggregation.SUM)
                .format(Formatters.currency("$#,##0.00")))
        .rowAxisDensity(Density.DENSE)      // every Status x Region pair
        .columnAxisDensity(Density.SPARSE)  // only the orders that exist
        .build();
```

Input is checked where it is made, so a mistake is reported with its position rather
than as an unrelated error later:

- Field ids must differ across both axes, and measure ids must differ.
- Each record needs one row label per row field and one column label per column
  field. Labels must not be `null`; use `""` for a blank.
- A record copies its paths and maps, so changing them afterwards has no effect.
- When two records name the same intersection, the later one replaces the earlier
  for its value, its flags and its column width. `model.getDuplicateRecordCount()`
  says how many were replaced.
- A dense axis multiplies its levels' values. Rendering refuses an axis with more than
  `maxAxisLeaves` leaves (1,000,000 by default) with a `PivotLimitException`, before
  the axis is built.

### Loading a payload

The model is plain Java, so it can be built directly with `PivotModel.builder(schema)`.
For the VIS reporting shape there is an adapter that takes an **already parsed**
payload, which is why this library needs no JSON dependency of its own — use whatever
your project already has.

```java
Map<String, Object> payload = yourJsonLibrary.parse(json);
PivotModel model = VisPayloadAdapter.toModel(payload, schema);
```

The adapter splits the flat `group` path into its two axes and recognises
`$columnTotal` records as the total row. Totals are never computed client side: where
the payload sends no value, the configured placeholder is shown, because summing a
unit price or a derived measure down a column would be meaningless.

### Rendering

```java
PivotRenderResult result = PivotTable.builder()
        .model(model)
        .pageSize(PageSize.A2, Orientation.LANDSCAPE)
        .theme(PivotThemes.businessAnalytics())
        .title("Sales by Status and Region")
        .notAvailablePlaceholder("n/a")
        .ppeRule("_75bb24a1_0", PivotStyle.create().fillColor(new Color(214, 240, 214)))
        .build()
        .renderTo(document);

result.panelCount();   // report tables the pivot was split into
result.unsplitWidth(); // width it would need as a single table
```

`autoPageSize(...)` picks the smallest of the given sizes that avoids splitting:

```java
.autoPageSize(Orientation.LANDSCAPE,
        PageSize.A4, PageSize.A3, PageSize.A2, PageSize.A1, PageSize.A0)
```

`PageSize` covers A0–A6, Letter, Legal and Tabloid in both orientations, and every
combination renders (`PivotOrientationMatrixTest`). For the sample report in
`PivotPageSizeDemoTest`, which is 2870pt wide, the same model lays out as one table on
A0 landscape and five on A4 landscape.

On narrow pages the pivot degrades in steps rather than failing:

1. Columns split into more panels, keeping column groups together where they fit.
2. A single column leaf wider than a whole panel has its measures divided across
   consecutive panels (its header is marked "(cont.)").
3. If the row headers still leave no room, every font and width floor shrinks
   uniformly, down to `minFontSize`.

Only a single measure column that cannot fit even after shrinking is reported as an
error, naming the column.

Options are checked as they are set (a negative margin or a zero row height throws
`IllegalArgumentException` straight away), and together when the renderer is made
(for example, a minimum column width above the maximum, or margins that leave no room
on the page). The renderer then works from its own copy of the options and theme, so
changing either afterwards has no effect on it, and `build()` never adds rules to a
theme you passed in. One renderer can render any number of times, but not from several
threads at once, because Boxable's `FontUtils` caches are shared and unsynchronized.

### Long pivots: pages, labels and page order

A pivot paginates its own rows rather than leaving page breaks to Boxable, drawing
one table per page. That lets every page open with its row labels:

- **Continued labels.** The first row of a page reprints every row group label whose
  group carries over from the page before, as `APAC (cont.)`. A group that genuinely
  starts on that row prints its plain label. Row header columns are sized for the
  suffix, so a reprinted label never wraps. Change or drop the suffix with
  `.continuedLabelSuffix("")`.
- **Group rules.** In the row header columns, horizontal lines mark groups, not rows:
  a group's rows run together, and a line is drawn only where the group ends (and at
  the foot of each page). Data cells keep their grid.
- **Captions.** When the rows span several pages, each caption names its row range,
  for example `Rows 103–136 of 500 · Columns 1–3 of 24 · Part 1 of 8`.

When a pivot splits both across into panels and down into pages, `PageOrder` picks
the sequence; both print the same pages:

```java
.pageOrder(PageOrder.DOWN_THEN_OVER)  // default: every row of panel 1, then panel 2, ...
.pageOrder(PageOrder.OVER_THEN_DOWN)  // every panel for rows 1-35, then rows 36-70, ...
```

`DOWN_THEN_OVER` reads one column group top to bottom and lets a panel start below the
previous one on the same page. `OVER_THEN_DOWN` puts a row's figures for every column
group on consecutive pages.

Pages are planned from measured row heights before anything is drawn. A single row
taller than a whole page cannot be planned around; Boxable then breaks it itself and the
page after opens without its row labels. `result.unplannedPageBreaks()` counts such
breaks, and is 0 for any normal pivot. With `.strictPagination(true)` the first such
break throws a `PivotPaginationException` instead.

A model with no records prints the title, if any, over a "No data" notice. Change the
text with `.noDataMessage("...")`, or pass `null` to add no pages at all.

A pivot too wide for the page even at the smallest font raises `PivotTooWideException`.
Only that exception triggers a retry at a smaller font, so an exception from your own
formatter or comparator surfaces unchanged.

### Formatting

`PivotTheme` layers styles, each overriding only the properties it sets:

```
dataCell -> measureCell -> rowBand -> rowGroup(BAND) -> totalRow -> naCell -> ppeRule
```

A row group can be colored from the same payload flags. A rule names a row field and
a `ppe` flag, and colors every group of that field containing at least one record
whose flag is `true`. Nothing is summed; only flags the payload sent are read:

```java
// Country label column turns orange for any country with an at_risk record.
.rowGroupRule("country", "at_risk", PivotStyle.create().fillColor(orange), RowGroupScope.LABEL)
// Every row of a flagged Status group is tinted, label columns and data cells alike.
.rowGroupRule("status", "priority", PivotStyle.create().fillColor(yellow), RowGroupScope.BAND)
```

`LABEL` colors only the group's own label column, down the whole group. `BAND` colors
that column, the deeper label columns and the data cells of the group's rows; it sits
above the row stripes but below the total row, `naCell` and cell `ppeRule` layers, so a
flagged cell still stands out inside a colored group.

Header slots are keyed by level (`columnHeader(0)`, `rowHeader(1)`, …), so every level
of nesting can look different at any depth. A `ppe` flag in the payload fires its rule
only when explicitly `true`. Start from `PivotThemes.businessAnalytics()` or
`PivotThemes.minimal()` and override the slots you care about.

### Worked example

`src/test/java/be/quodlibet/boxable/pivot/PivotPageSizeDemoTest.java` renders the
sample payload in `src/test/resources/pivot/sales-vis-payload.json` at every page
size, writing to `target/pivot/`.

## Building from Source

To build Boxable from source:

```bash
# Clone the repository
git clone https://github.com/LogiComposer/boxable.git
cd boxable

# Build with Maven
mvn clean compile

# Run tests
mvn test

# Create JAR
mvn package

# Install to local repository
mvn install
```

### Requirements
- JDK 11 or higher to build (the jar targets Java 8)
- Maven 3.6 or higher
- Apache PDFBox 3.0.2+


### Development Setup
1. Fork the repository
2. Create a feature branch
3. Make your changes with tests
4. Ensure all tests pass: `mvn test`
5. Submit a pull request


## Releasing to Artifactory

Releases are published to the `ext` repository on Artifactory:
`https://maven.zoomdata.com/artifactory/ext/com/logi/composer/boxable/`.
Each version can be published only once. A version that is already there is rejected, so bump the version instead of re-releasing.
For one-time repository setup, see [RELEASING.md](RELEASING.md).

### Before the first release
The `artifactory-release` environment needs the `ARTIFACTORY_USER` and `ARTIFACTORY_TOKEN` secrets, from a deploy-only account. Set them like this; each command asks for the value:
```bash
gh secret set ARTIFACTORY_USER --env artifactory-release
gh secret set ARTIFACTORY_TOKEN --env artifactory-release
```

### Release through GitHub (preferred)

1. **Set the release version on master, then tag and push it.** If master is protected, change the version through a PR, then tag the merged commit.
   ```bash
   git switch master && git pull
   mvn versions:set -DnewVersion=1.9.0 -DgenerateBackupPoms=false
   git commit -am "Release 1.9.0"
   git tag 1.9.0
   git push origin master 1.9.0
   ```
2. **Create the GitHub Release.** This starts the **Artifactory Release** workflow:
   ```bash
   gh release create 1.9.0 --target master --title "1.9.0" --generate-notes
   ```
   To start the workflow by hand instead: `gh workflow run artifactory-release.yml -f tag=1.9.0`
3. **The `build` job runs.** It stops unless:
   - the tag is on master
   - the tag matches the pom version
   - the version is not a SNAPSHOT
   - the version is not in Artifactory yet

   It then builds, runs the tests, and lists the jar checksums in the job summary.
4. **Approve the upload.** A reviewer for the `artifactory-release` environment opens the workflow run, clicks **Review deployments**, ticks `artifactory-release` and clicks **Approve and deploy**.
5. **The `publish` job uploads the files.** It sends the jar, the sources jar and the pom to `ext`, then downloads them again to check they match what was built.
6. **Check the result.**
   ```bash
   curl -s https://maven.zoomdata.com/artifactory/api/storage/ext/com/logi/composer/boxable/1.9.0
   ```
7. **Move master to the next development version.**
   ```bash
   mvn versions:set -DnewVersion=1.9.1-SNAPSHOT -DgenerateBackupPoms=false
   git commit -am "Prepare 1.9.1-SNAPSHOT" && git push origin master
   ```

A failed or rejected run publishes nothing.

### Release from a local machine (fallback)

Do step 1 above. Then, on `master` at the tagged commit, run:
```bash
scripts/release.sh --dry-run   # checks and build only, publishes nothing
scripts/release.sh             # shows a summary; type the version to publish
```
The script uses the `zoomdata-artifactory-libs` server entry in `~/.m2/settings.xml`. To use a different entry, set `ARTIFACTORY_SERVER_ID`.


## API Reference

### Core Classes

| Class | Description |
|-------|-------------|
| `BaseTable` | Main table implementation with page management |
| `Row<T>` | Table row containing cells |
| `Cell<T>` | Individual table cell with content and styling |
| `DataTable` | Utility for CSV and List data import |
| `Paragraph` | Text formatting with HTML support |

### Enums

| Enum | Values | Description |
|------|--------|-------------|
| `HorizontalAlignment` | LEFT, CENTER, RIGHT | Text horizontal alignment |
| `VerticalAlignment` | TOP, MIDDLE, BOTTOM | Text vertical alignment |
| `TextType` | Various text formatting options | Text styling options |

### Supported HTML Tags

| Tag | Description | Example |
|-----|-------------|---------|
| `<b>` | Bold text | `<b>Bold</b>` |
| `<i>` | Italic text | `<i>Italic</i>` |
| `<br>` | Line break | `Line 1<br>Line 2` |
| `<p>` | Paragraph | `<p>Paragraph text</p>` |
| `<ul>` | Unordered list | `<ul><li>Item</li></ul>` |
| `<ol>` | Ordered list | `<ol><li>Item</li></ol>` |
| `<li>` | List item | `<li>List item</li>` |

## Contributors

Special thanks to these awesome contributors who have helped make Boxable better:

- [@johnmanko](https://github.com/johnmanko) - Core development and features
- [@Vobarian](https://github.com/vobarian) - Bug fixes and improvements
- [@Giboow](https://github.com/giboow) - Feature enhancements
- [@Ogmios-Voice](https://github.com/ogmios-voice) - Documentation and testing
- [@zaqpiotr](https://github.com/zaqpiotr) - Performance optimizations
- [@Frulenzo](https://github.com/Frulenzo) - HTML support improvements
- [@dgautier](https://github.com/dgautier) - Core architecture
- [@ZeerDonker](https://github.com/ZeerDonker) - Font management
- [@dobluth](https://github.com/dobluth) - Image handling
- [@schmitzhermes](https://github.com/schmitzhermes) - Multi-page support


---

## License

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
