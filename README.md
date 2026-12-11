# Mini DBMS (`db_proj`)

A small Java DBMS: recursive-descent front end, one file per table, and an on-disk BST index per keyed table.

## Group members

| Role | Name | GitHub |
|---|---|---|
| Partner A: Front End (parsing + queries) | Miles Padot | mpadot |
| Partner B: Back End (storage + indexing) | Harrison Mount | Harry-Stack256 |

## Requirements

- Recursive descent parsing
- One data file per table (header + tuples)
- Separate BST index file per primary-key / `LET KEY` table
- Runs with stock JDK only (tested with Temurin JDK 25; also fine on JDK 17+)

Spec: `ProjectFiles/project.doc`  
Test script: `project-test-data.txt`

## Build and run (COSC lab / Windows / macOS)

From the project root:

```bat
javac -encoding UTF-8 -d out src/Main.java src/lexer/*.java src/parser/*.java src/parser/commands/*.java src/exec/*.java ProjectFiles/catalog/*.java ProjectFiles/dataBaseEngine/*.java
mkdir out\META-INF\services
copy src\META-INF\services\exec.CommandProcessor out\META-INF\services\
java -cp out Main
```

PowerShell one-liner:

```powershell
$sources = Get-ChildItem src,ProjectFiles -Recurse -Filter *.java |
  Where-Object { $_.FullName -notmatch '\\test\\' -and $_.Name -ne 'RandomAccessFileExample.java' }
javac -encoding UTF-8 -d out $sources.FullName
Copy-Item -Recurse -Force src\META-INF out\
java -cp out Main
```

Then either:

- type / paste commands from `project-test-data.txt` interactively, or
- run `input project-test-data.txt;` then `exit;`

Data files are stored under `data/<database>/`.

## Submission artifacts

| File | Meaning |
|---|---|
| `file1.output` | Interactive-style transcript (each command + result) |
| `file2.output` | Output from `input project-test-data.txt;` |
| `submission/file3.html` | Test script with remaining gaps highlighted in **red** (open in a browser or Word) |

Regenerate transcripts after a clean `data/` wipe:

```powershell
Remove-Item -Recurse -Force data -ErrorAction SilentlyContinue
java -cp out TranscriptRunner project-test-data.txt > file1.output
Remove-Item -Recurse -Force data -ErrorAction SilentlyContinue
"input project-test-data.txt;`nexit;" | java -cp out Main > file2.output
```

## Architecture

```
input text
  -> Lexer / Parser (Miles) -> Command AST
  -> DbCommandProcessor (ServiceLoader) 
       -> Catalog / Database / TableFile / BSTIndex (Harrison + integration)
       -> SelectExecutor / Evaluator / Printer
```

## Notes

- Keywords, names, and string compares are case-insensitive; numbers compare as doubles (`1 = 1.0`).
- Primary-key lookup uses the BST; non-key scans on keyed tables walk the BST in order.
- `DELETE` with no `WHERE` drops all tuples **and** the schema/files.
- `LET ... KEY` materializes a result table; duplicate key rows from a join keep the first row.
- Deliberate bad commands in the test script print an error and continue (do not crash).
