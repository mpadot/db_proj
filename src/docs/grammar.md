# Command grammar

The notation below uses `{ X }` for zero or more repetitions, `[ X ]` for an optional part, and `|` for alternatives. Every command is terminated by a semicolon. Whitespace, including newlines, may appear between grammar elements. Keywords, identifiers, and string comparisons are case-insensitive.

```ebnf
<command> ::= <create-database>
            | <use-database>
            | <create-table>
            | <describe>
            | <rename>
            | <insert>
            | <update>
            | <select>
            | <let>
            | <delete>
            | <input>
            | <exit>

<statement> ::= <command> ";"

<create-database> ::= CREATE DATABASE <ident>
<use-database> ::= USE <ident>

<create-table> ::= CREATE TABLE <ident> "(" <attribute-list> ")"
<attribute-list> ::= <attribute> { "," <attribute> }
<attribute> ::= <ident> <data-type> [ PRIMARY KEY ]
<data-type> ::= INTEGER | FLOAT | TEXT

<describe> ::= DESCRIBE ( <ident> | ALL )

<rename> ::= RENAME <ident> "(" <ident-list> ")"
<ident-list> ::= <ident> { "," <ident> }

<insert> ::= INSERT <ident> VALUES "(" <value-list> ")"
<value-list> ::= <value> { "," <value> }

<update> ::= UPDATE <ident> SET <assignment-list> [ WHERE <condition> ]
<assignment-list> ::= <assignment> { "," <assignment> }
<assignment> ::= <ident> "=" <value>

<select> ::= SELECT <select-list> FROM <table-list> [ WHERE <condition> ]
<select-list> ::= <select-item> { "," <select-item> }
<select-item> ::= <ident> | <aggregate>
<aggregate> ::= <aggregate-name> "(" ( <ident> | "*" ) ")"
<aggregate-name> ::= COUNT | MIN | MAX | AVERAGE
<table-list> ::= <ident> { "," <ident> }

<let> ::= LET <ident> [ KEY <ident> ] <select>

<delete> ::= DELETE <ident> [ WHERE <condition> ]

<input> ::= INPUT <file-name> [ OUTPUT <file-name> ]
<file-name> ::= <ident> | <string>

<exit> ::= EXIT

<condition> ::= <comparison> { ( AND | OR ) <comparison> }
<comparison> ::= <ident> <rel-op> ( <value> | <ident> )
<rel-op> ::= "=" | "!=" | "<" | "<=" | ">" | ">="

<value> ::= <integer> | <float> | <string>

<ident> ::= <letter> { <letter> | <digit> }
<integer> ::= [ "-" ] <digit> { <digit> }
<float> ::= [ "-" ] <digit> { <digit> } "." <digit> { <digit> }
<string> ::= '"' { <any-character-except-quote> } '"'

<letter> ::= "A" | ... | "Z" | "a" | ... | "z"
<digit> ::= "0" | "1" | ... | "9"
```

## Notes

- The grammar lists valid syntax. Semantic checks such as duplicate attributes, missing tables, type mismatches, and invalid primary keys happen after parsing.
- `<condition>` permits a left-to-right chain of `AND` and `OR`, matching the test input. The evaluator/parser must agree on how mixed chains are grouped; confirm precedence with the instructor if the specification defines it.
- `DELETE <ident>` without a `WHERE` clause is syntactically valid. Per the README, its execution removes the tuples and the table schema.
- The test data includes malformed commands intentionally. They should produce clear errors rather than being accepted by these productions or crashing the program.
- The README gives this syntax as a starting point. Confirm any unspecified details (such as filename quoting and `LET` rules) against `ProjectFiles/project.doc` and the instructor's guidance.
