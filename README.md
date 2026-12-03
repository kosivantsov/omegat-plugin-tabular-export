# Export OmegaT project (`org.truetranslation`)

Export OmegaT project segments in tabular formats (CSV, TSV, XLSX, ODS, Plain Text) or via user-created Groovy exporters, from the OmegaT GUI and the command line.

## Build (Java 11)

```bash
./gradlew shadowJar -PomegatJar=/path/to/OmegaT.jar
```

Copy `build/libs/omegat-plugin-tabular-export-0.7.0.jar` into your OmegaT `plugins/` directory.

## Segment ranges

Scope "Segment range" accepts lists such as `2-15, 17, 23, 75-110`. Spaces are ignored, each `low-high` pair must go from the lower to the higher number, and items may be in any order. Flat layouts keep the typed order; per-file and multi-sheet layouts always use project order. Malformed ranges block the export with a warning.

Variables: `${range}` (for example `2-15,17`) and `${range_lz}` (zero-padded to the width of the highest segment number).

## Mnemonics

Mnemonics are defined in `Bundle.properties` with `&` before the letter (`&&` for a literal ampersand). Letters must be unique among controls visible together; the CSV/TSV, Plain Text and Spreadsheet option panels may reuse each other's letters.
