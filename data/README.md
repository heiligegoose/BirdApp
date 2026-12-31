# The bird guide

Test data for 62 birds. Claude wrote it from general knowledge, so replace it before anyone relies on it.

Everything in `app/` goes into the app as it is:

| File | What it is |
|---|---|
| `app/birds.json` | The birds: names, group, size, months, texts, picture |
| `app/ranges.geojson` | A rough distribution map for each bird |
| `app/plates.json` | The comparison pages: which birds, and where each line points |
| `app/places.json`, `app/land.geojson` | Towns and country outlines for the maps |
| `app/pictures/` | Drawings, one file per picture |

These stay on the computer:

| File | What it is |
|---|---|
| `birds.csv` | The same birds as a sheet, one row each. Opens in Excel |
| `replace.py` | Swaps in better information from another file |
| `maps/` | Says which of their columns is which of ours |

## Replacing the data

1. Copy `maps/example.json`. On the left goes the column name in the new file, on the right our field.
2. See what would change: `python3 replace.py --map maps/mine.json new-file.csv`
3. Happy with it? Run the same line with `--save` at the end, then build the app again.

It reads csv, tsv, json, geojson, xlsx (needs `pip install openpyxl`) and sqlite. Birds are matched on the names or numbers under
`match`. Empty cells never wipe anything, and birds the new file doesn't have keep what they had.

- **More birds:** set `add_new_birds` to `true` and birds we don't have yet are added.
- **Pictures:** put the file (svg, png, jpg or webp) in `app/pictures/` and its name in `media.picture`. A web address works too, but
  then the picture needs internet.
- **Calls:** put the recording (mp3, ogg or m4a) in `app/calls/` and its name in `media.call_audio`. The play button then appears.
- **Nested files and databases:** `"inside"` names the list, sheet or table, such as `"results.birds"`.
  Fields inside fields use dots: `"size.length"`.
- **Real maps:** use a geojson file, match on `"properties.<name field>"`, and set `"geometry": "range"`.
- **Editing by hand:** change `birds.csv`, then load it with `--map maps/our-sheet.json birds.csv --save`.
  Start from the newest `birds.csv`, because an old copy puts old values back.

`python3 replace.py` on its own lists every field, how many birds have it, and where it came from.
Anything still marked `claude-draft` is test data.
