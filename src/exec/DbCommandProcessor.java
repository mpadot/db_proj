package exec;

import java.io.IOException;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import catalog.Attribute;
import catalog.Catalog;
import catalog.Insertion;
import catalog.Type;
import dataBaseEngine.Database;
import dataBaseEngine.TableFile;
import parser.commands.Command;
import parser.commands.CreateDatabase;
import parser.commands.CreateTable;
import parser.commands.Delete;
import parser.commands.Describe;
import parser.commands.Insert;
import parser.commands.Let;
import parser.commands.Rename;
import parser.commands.Select;
import parser.commands.Update;
import parser.commands.UseDatabase;

//This is the thing Main loads through ServiceLoader.
//It takes my parsed Command objects and actually runs them against Harrison's storage stuff.
public class DbCommandProcessor implements CommandProcessor {
    private final Catalog catalog;
    private final SelectExecutor selectExecutor;
    private final Printer printer;
    private final Evaluator evaluator;

    public DbCommandProcessor() {
        this(new Catalog());
    }

    public DbCommandProcessor(Catalog catalog) {
        this.catalog = catalog;
        this.selectExecutor = new SelectExecutor();
        this.printer = new Printer();
        this.evaluator = new Evaluator();
    }

    //Figures out which command we got and sends it to the right helper
    @Override
    public void execute(Command command, PrintStream output) {
        try {
            if (command instanceof CreateDatabase) {
                createDatabase((CreateDatabase) command, output);
            } else if (command instanceof UseDatabase) {
                useDatabase((UseDatabase) command, output);
            } else if (command instanceof CreateTable) {
                createTable((CreateTable) command, output);
            } else if (command instanceof Describe) {
                describe((Describe) command, output);
            } else if (command instanceof Rename) {
                rename((Rename) command, output);
            } else if (command instanceof Insert) {
                insert((Insert) command, output);
            } else if (command instanceof Update) {
                update((Update) command, output);
            } else if (command instanceof Delete) {
                delete((Delete) command, output);
            } else if (command instanceof Select) {
                select((Select) command, output);
            } else if (command instanceof Let) {
                let((Let) command, output);
            } else {
                output.println("Error: unsupported command type: " + command.getClass().getSimpleName());
            }
        } catch (RuntimeException | IOException exception) {
            //Don't crash on a bad command, just print it and keep going
            output.println("Error: " + exception.getMessage());
        }
    }

    //Called on EXIT so the next run can reload everything
    @Override
    public void save(PrintStream output) {
        try {
            catalog.save();
            output.println("Database state saved.");
        } catch (IOException exception) {
            output.println("Error saving database state: " + exception.getMessage());
        }
    }

    private void createDatabase(CreateDatabase command, PrintStream output) {
        catalog.createDatabase(command.name);
        output.println("Database created: " + command.name);
    }

    private void useDatabase(UseDatabase command, PrintStream output) {
        catalog.use(command.name);
        output.println("Using database: " + command.name);
    }

    //Turns my parser AttributeDefinitions into catalog Attributes Harrison's TableFile expects
    private void createTable(CreateTable command, PrintStream output) throws IOException {
        Database database = requireDatabase();
        if (command.attributes == null || command.attributes.isEmpty()) {
            throw new IllegalArgumentException("CREATE TABLE requires at least one attribute");
        }
        List<Attribute> attributes = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        for (CreateTable.AttributeDefinition definition : command.attributes) {
            if (definition.name == null || definition.name.isBlank()) {
                throw new IllegalArgumentException("Attribute name is required");
            }
            for (String existing : seen) {
                if (existing.equalsIgnoreCase(definition.name)) {
                    throw new IllegalArgumentException("Duplicate attribute name: " + definition.name);
                }
            }
            if (definition.dataType == null) {
                throw new IllegalArgumentException("Attribute type is required for: " + definition.name);
            }
            seen.add(definition.name);
            attributes.add(new Attribute(parseType(definition.dataType), definition.primaryKey, definition.name));
        }
        if (database.hasTable(command.name)) {
            throw new IllegalArgumentException("Table already exists: " + command.name);
        }
        TableFile table = new TableFile(database.getDirectory(),
                new catalog.CreateTable(command.name, attributes));
        catalog.addTable(table);
        output.println("Table created: " + command.name);
    }

    private void describe(Describe command, PrintStream output) {
        Database database = requireDatabase();
        if (command.describeAll) {
            List<TableFile> tables = database.getTables();
            if (tables.isEmpty()) {
                output.println("No tables in the current database.");
                return;
            }
            for (TableFile table : tables) {
                output.println(table.describe());
                output.println();
            }
            return;
        }
        output.println(catalog.getTable(command.tableName).describe());
    }

    private void rename(Rename command, PrintStream output) {
        TableFile table = catalog.getTable(command.tableName);
        table.rename(command.attributeNames);
        output.println("Table renamed attributes: " + command.tableName);
    }

    private void insert(Insert command, PrintStream output) throws IOException {
        TableFile table = catalog.getTable(command.tableName);
        boolean ok = table.insert(new Insertion(command.values));
        if (!ok) {
            throw new IllegalArgumentException(
                    "INSERT rejected (arity, domain, null key, or duplicate key) for table "
                            + command.tableName);
        }
        output.println("1 row inserted into " + command.tableName);
    }

    //Walks the table, checks WHERE with my Evaluator, then writes the new values back
    private void update(Update command, PrintStream output) throws IOException {
        TableFile table = catalog.getTable(command.tableName);
        int updated = 0;
        for (Long offset : table.listActiveOffsets()) {
            List<Object> values = table.readRowAt(offset.longValue());
            if (values == null) {
                continue;
            }
            Map<String, Object> row = table.rowMap(values);
            if (!evaluator.matches(command.condition, row)) {
                continue;
            }
            List<Object> newValues = new ArrayList<>(values);
            for (Update.Assignment assignment : command.assignments) {
                int index = table.findAttributeIndex(assignment.attributeName);
                if (index < 0) {
                    throw new IllegalArgumentException("Unknown attribute: " + assignment.attributeName);
                }
                Object coerced = table.coerceAttributeValue(assignment.attributeName, assignment.value);
                newValues.set(index, coerced);
            }
            table.replaceRow(offset.longValue(), values, newValues);
            updated++;
        }
        output.println(updated + " row(s) updated in " + command.tableName);
    }

    //No WHERE means wipe the whole table (schema too), otherwise just kill matching rows
    private void delete(Delete command, PrintStream output) throws IOException {
        if (command.condition == null) {
            catalog.dropTable(command.tableName);
            output.println("Table deleted (all tuples and schema): " + command.tableName);
            return;
        }
        TableFile table = catalog.getTable(command.tableName);
        int deleted = 0;
        //Copy the offset list first so deleting while looping doesn't get weird
        for (Long offset : new ArrayList<>(table.listActiveOffsets())) {
            List<Object> values = table.readRowAt(offset.longValue());
            if (values == null) {
                continue;
            }
            Map<String, Object> row = table.rowMap(values);
            if (!evaluator.matches(command.condition, row)) {
                continue;
            }
            table.deleteAt(offset.longValue(), values);
            deleted++;
        }
        output.println(deleted + " row(s) deleted from " + command.tableName);
    }

    //SELECT just reuses my SelectExecutor + Printer, backend only has to hand over rows
    private void select(Select command, PrintStream output) {
        SelectExecutor.Result result = selectExecutor.execute(command, this::rowsForTable);
        printer.print(result, output);
    }

    //Runs the SELECT, builds a real table from the result, optional KEY becomes the PK/BST
    private void let(Let command, PrintStream output) throws IOException {
        Database database = requireDatabase();
        if (database.hasTable(command.tableName)) {
            throw new IllegalArgumentException("Table already exists: " + command.tableName);
        }
        SelectExecutor.Result result = selectExecutor.execute(command.select, this::rowsForTable);
        List<Attribute> attributes = new ArrayList<>();
        for (int i = 0; i < result.columns.size(); i++) {
            String column = result.columns.get(i);
            boolean primary = command.keyName != null && column.equalsIgnoreCase(command.keyName);
            Type type = inferType(result, i);
            attributes.add(new Attribute(type, primary, column));
        }
        if (command.keyName != null) {
            boolean found = false;
            for (Attribute attribute : attributes) {
                if (attribute.getName().equalsIgnoreCase(command.keyName)) {
                    found = true;
                    attribute.setPrimarykey(true);
                }
            }
            if (!found) {
                throw new IllegalArgumentException("LET KEY must be one of the selected attributes: "
                        + command.keyName);
            }
        }
        TableFile table = new TableFile(database.getDirectory(),
                new catalog.CreateTable(command.tableName, attributes));
        int inserted = 0;
        int skipped = 0;
        for (List<Object> row : result.rows) {
            if (table.insert(new Insertion(row))) {
                inserted++;
            } else {
                //Joins can spit out the same KEY twice so I just keep the first one
                skipped++;
            }
        }
        catalog.addTable(table);
        output.println("Table created from SELECT: " + command.tableName
                + " (" + inserted + " row(s)"
                + (skipped > 0 ? ", " + skipped + " duplicate key row(s) skipped" : "")
                + ")");
    }

    //SelectExecutor asks for rows by table name, so pull them from the current DB
    private List<Map<String, Object>> rowsForTable(String tableName) {
        try {
            return catalog.getTable(tableName).readRowsAsMaps();
        } catch (IOException exception) {
            throw new IllegalArgumentException("Could not read table " + tableName + ": "
                    + exception.getMessage(), exception);
        }
    }

    private Database requireDatabase() {
        Database database = catalog.getCurrentDB();
        if (database == null) {
            throw new IllegalArgumentException("No database selected. Use USE <name> first.");
        }
        return database;
    }

    //Parser gives me type names as strings, storage wants the Type enum
    private Type parseType(String dataType) {
        String normalized = dataType.trim().toUpperCase(Locale.ROOT);
        switch (normalized) {
            case "INTEGER":
            case "INT":
                return Type.Integer;
            case "FLOAT":
            case "REAL":
            case "DOUBLE":
                return Type.Float;
            case "TEXT":
            case "STRING":
                return Type.Text;
            default:
                throw new IllegalArgumentException("Unsupported attribute type: " + dataType);
        }
    }

    //For LET I guess the column type from whatever values showed up in the SELECT
    private Type inferType(SelectExecutor.Result result, int columnIndex) {
        for (List<Object> row : result.rows) {
            Object value = row.get(columnIndex);
            if (value instanceof Integer) {
                return Type.Integer;
            }
            if (value instanceof Number) {
                return Type.Float;
            }
            if (value instanceof CharSequence) {
                return Type.Text;
            }
        }
        return Type.Text;
    }
}
