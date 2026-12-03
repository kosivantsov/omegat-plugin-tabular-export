# Export OmegaT project

An export-only OmegaT plugin (Java 11) for exporting OmegaT project segments to **CSV**, **TSV**, **XLSX**, **ODS**, **Plain Text**, and **XLIFF 1.2** (with optional Okapi Rainbow `.xlf2tmx.rnb` project generation).

## Building

```bash
./gradlew shadowJar -PomegatJar=/path/to/OmegaT.jar
```

The resulting plugin JAR is written to `build/libs/omegat-plugin-tabular-export-<version>.jar`. Copy it into OmegaT's `plugins/` directory.

## GUI Usage

1. Open a project in OmegaT and choose **Project → Export OmegaT project…** (the menu item is disabled when no project is loaded).
2. Choose **Format** (`csv`, `tsv`, `xlsx`, `ods`, `txt`, `xliff`), **Layout**, and **Scope**:
   - **Layouts**: `Single flat file`, `Separate file per source file`, or `Multi-sheet workbook (with Master Sheet)` (XLSX/ODS).
   - **Scopes**: `Whole project`, `Current file`, or `Segment range` (e.g., `2-15, 17, 75-110`).
   - If an editor filter is active, **Export only filtered segments** appears.
3. Configure segment handling:
   - **Skip tag-only segments**: skips segments whose source text consists solely of protected parts/tags (default on for `xliff`).
   - **Substitute untranslated target** / **Substitute empty translation**: replace empty or untranslated targets with custom text. Use `${source}` (or the **Insert `${source}`** button) to copy the source text.
4. Select and reorder columns (hidden for `xliff`).
5. Use **Variables…** to inspect available filename/header template variables (`${projectName}`, `${srcLang}`, `${tgtLang}`, `${range}`, `${date}`, etc.).
6. Use **Set Default** or **Save Profile…** to store settings globally (`~/.omegat/tabular-export.properties`) or per project (`<project>/omegat/tabular-export.properties`).

### Format-Specific Options

- **CSV / TSV**: separator, quote character, field quoting policy (`MINIMAL`, `ALL`, `NON_NUMERIC`, `NONE`), quote escaping (`DOUBLE`, `BACKSLASH`), and line-break handling (`KEEP`, `ESCAPE_LF`, `SPACE`).
- **Plain Text**: segment separator (`EMPTY_LINE`, `NONE`, `CUSTOM`), include column headers, and combine segments into paragraphs (skipped tag-only segments do not split paragraphs).
- **Spreadsheets (XLSX / ODS)**:
  - **Include Master Sheet** (`MULTI_SHEET` layout): adds a `Master Sheet` index with hyperlinks to sheets `1..N` and back-links from each sheet's banner row.
  - **Mark paragraph start**: top border on paragraph-starting segments.
  - **Highlight repeated / non-unique segments**: yellow fill.
  - **Style alternative translations**: bold italic text with a thick left border.
  - **Highlight segments with notes or comments**: light blue fill.
- **XLIFF 1.2**:
  - **Lowercase language codes**: outputs lowercase `source-language` / `target-language` / `xml:lang` attributes (default on).
  - **Add `xml:space="preserve"`**: preserves whitespace on `<trans-unit>` elements (default on).
  - **Comment / Note `<note from=...>`**: configurable `from` attribute values for segment comments (`omegat-comment`) and TMX notes (`omegat-note`).
  - **Include filename marker unit (`id="0"`)**: adds a leading `id="0"` unit with `<ph id="filename">==FILENAME: "..."==</ph>` (`FLAT` layout only, default on).
  - **Generate Okapi Rainbow project (`.xlf2tmx.rnb`)**: writes a `.xlf2tmx.rnb` pipeline file next to the XLIFF output, with a sub-option **Output only approved entries during XLIFF to TMX conversion** (both default on).

## CLI Usage

The plugin JAR includes `TabularExportCli` as its `Main-Class`. Run it with OmegaT's classpath:

```bash
java -cp "omegat-plugin-tabular-export.jar:/path/to/OmegaT.jar:/path/to/OmegaT/lib/*" \
  org.truetranslation.omegat.tabularexport.cli.TabularExportCli [OPTIONS] <projectDir>
```

### Options

| Option | Description |
| --- | --- |
| `-f`, `--format` | Output format ID: `csv`, `tsv`, `xlsx`, `ods`, `txt`, `xliff` |
| `-l`, `--layout` | `FLAT`, `PER_FILE`, `MULTI_SHEET` |
| `-s`, `--scope` | `WHOLE_PROJECT`, `CURRENT_FILE`, `RANGE` |
| `--file` | Relative source file path (when `--scope CURRENT_FILE`) |
| `--range` | Segment range, e.g. `"2-15, 17, 75-110"` (when `--scope RANGE`) |
| `--tags` | Tag mode: `VERBATIM`, `STRIPPED`, `PLACEHOLDER` |
| `-o`, `--output-dir` | Output directory (relative to project root or absolute) |
| `-c`, `--config` | Override `.properties` configuration file |
| `--strict` | Abort with non-zero exit code if any fallback notice occurs |

### Custom `.properties` Override (`-c` / `--config`)

Passing `-c <file.properties>` loads an unprefixed `.properties` file on top of the active profile, allowing you to override any export option for automated/CI runs without modifying global or project defaults.

Supported keys include:

```properties
output.dir=output/ci
output.filename.template=${projectName}_${srcLangCode}-${tgtLangCode}_${date}
skip.tagOnly=true
untranslated.sub.enabled=true
untranslated.sub.text=${source}
empty.sub.enabled=false
empty.sub.text=<EMPTY>
columns=seg_num,source,target,note,comment
xliff.lowercaseLangs=true
xliff.preserveSpace=true
xliff.rainbowEnabled=true
xliff.rainbowApprovedOnly=true
```

### Examples

Export the whole project to a multi-sheet Excel workbook:

```bash
java -cp "omegat-plugin-tabular-export.jar:/opt/OmegaT/OmegaT.jar:/opt/OmegaT/lib/*" \
  org.truetranslation.omegat.tabularexport.cli.TabularExportCli \
  -f xlsx -l MULTI_SHEET -s WHOLE_PROJECT /path/to/my-project
```

Export a specific segment range to TSV with stripped tags:

```bash
java -cp "omegat-plugin-tabular-export.jar:/opt/OmegaT/OmegaT.jar:/opt/OmegaT/lib/*" \
  org.truetranslation.omegat.tabularexport.cli.TabularExportCli \
  -f tsv -l FLAT -s RANGE --range "1-50, 75, 100-120" --tags STRIPPED \
  -o /tmp/exports /path/to/my-project
```

Export a single source file to XLIFF 1.2:

```bash
java -cp "omegat-plugin-tabular-export.jar:/opt/OmegaT/OmegaT.jar:/opt/OmegaT/lib/*" \
  org.truetranslation.omegat.tabularexport.cli.TabularExportCli \
  -f xliff -l FLAT -s CURRENT_FILE --file "docs/intro.docx" \
  /path/to/my-project
```

Export using a custom `.properties` override in strict mode:

```bash
java -cp "omegat-plugin-tabular-export.jar:/opt/OmegaT/OmegaT.jar:/opt/OmegaT/lib/*" \
  org.truetranslation.omegat.tabularexport.cli.TabularExportCli \
  -c /path/to/custom-export.properties --strict /path/to/my-project
```
