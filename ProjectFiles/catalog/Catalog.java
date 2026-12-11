package catalog;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import dataBaseEngine.Database;
import dataBaseEngine.TableFile;

//Keeps track of every database and which one we're currently using.
//Also writes a little catalog.meta file so stuff survives EXIT / restart.
public class Catalog {

    private final Map<String, Database> catalogOfDBs;
    private Database currentDB;
    private final File rootDirectory;
    private final File catalogFile;

    public Catalog() {
        this(new File("data"));
    }

    public Catalog(File rootDirectory) {
        this.rootDirectory = rootDirectory;
        this.catalogOfDBs = new LinkedHashMap<>();
        this.catalogFile = new File(rootDirectory, "catalog.meta");
        rootDirectory.mkdirs();
        try {
            load();
        } catch (IOException exception) {
            throw new IllegalStateException("Could not load catalog: " + exception.getMessage(), exception);
        }
    }

    public boolean hasDB(String name) {
        return findDbKey(name) != null;
    }

    //Makes a new DB folder under data/<name>
    public void createDatabase(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Database name is required");
        }
        if (hasDB(name)) {
            throw new IllegalArgumentException("Database already exists: " + name);
        }
        File dbDir = new File(rootDirectory, name.toLowerCase(Locale.ROOT));
        Database database = new Database(name, dbDir);
        catalogOfDBs.put(name.toLowerCase(Locale.ROOT), database);
    }

    //Switches the "current" database (USE ...)
    public Database use(String name) {
        String key = findDbKey(name);
        if (key == null) {
            throw new IllegalArgumentException("Database does not exist: " + name);
        }
        currentDB = catalogOfDBs.get(key);
        return currentDB;
    }

    public Database getCurrentDB() {
        return currentDB;
    }

    //Looks up a table in whatever DB is selected right now
    public TableFile getTable(String name) {
        if (currentDB == null) {
            throw new IllegalArgumentException("No database selected. Use USE <name> first.");
        }
        TableFile table = currentDB.getTable(name);
        if (table == null) {
            throw new IllegalArgumentException("Table does not exist: " + name);
        }
        return table;
    }

    public void addTable(TableFile table) {
        if (currentDB == null) {
            throw new IllegalArgumentException("No database selected. Use USE <name> first.");
        }
        if (currentDB.hasTable(table.getTableName())) {
            throw new IllegalArgumentException("Table already exists: " + table.getTableName());
        }
        currentDB.addTable(table);
    }

    //DELETE with no WHERE — wipe the files and forget the table
    public void dropTable(String tableName) throws IOException {
        TableFile table = getTable(tableName);
        table.destroy();
        currentDB.removeTable(tableName);
    }

    public List<Database> databases() {
        return new ArrayList<>(catalogOfDBs.values());
    }

    //Writes which DBs/tables exist so the next run can open them again
    public void save() throws IOException {
        rootDirectory.mkdirs();
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(catalogFile))) {
            for (Database database : catalogOfDBs.values()) {
                writer.write("DB " + database.getName());
                writer.newLine();
                if (currentDB != null && currentDB.getName().equalsIgnoreCase(database.getName())) {
                    writer.write("CURRENT " + database.getName());
                    writer.newLine();
                }
                for (TableFile table : database.getTables()) {
                    writer.write("TABLE " + database.getName() + " " + table.getTableName());
                    writer.newLine();
                    table.flushIndex();
                }
            }
        }
    }

    //Reads catalog.meta and reopens each table file that still exists on disk
    private void load() throws IOException {
        if (!catalogFile.exists()) {
            return;
        }
        String currentName = null;
        try (BufferedReader reader = new BufferedReader(new FileReader(catalogFile))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }
                String[] parts = line.split("\\s+");
                if (parts[0].equalsIgnoreCase("DB") && parts.length >= 2) {
                    String dbName = parts[1];
                    if (!hasDB(dbName)) {
                        File dbDir = new File(rootDirectory, dbName.toLowerCase(Locale.ROOT));
                        catalogOfDBs.put(dbName.toLowerCase(Locale.ROOT), new Database(dbName, dbDir));
                    }
                } else if (parts[0].equalsIgnoreCase("CURRENT") && parts.length >= 2) {
                    currentName = parts[1];
                } else if (parts[0].equalsIgnoreCase("TABLE") && parts.length >= 3) {
                    String dbName = parts[1];
                    String tableName = parts[2];
                    Database database = catalogOfDBs.get(findDbKey(dbName));
                    if (database == null) {
                        continue;
                    }
                    File tableFile = new File(database.getDirectory(), tableName + ".txt");
                    if (!tableFile.exists()) {
                        continue;
                    }
                    TableFile loaded = TableFile.openExisting(database.getDirectory(), tableName);
                    database.addTable(loaded);
                }
            }
        }
        if (currentName != null && hasDB(currentName)) {
            currentDB = catalogOfDBs.get(findDbKey(currentName));
        }
    }

    //Case-insensitive lookup since the whole DBMS is case-insensitive
    private String findDbKey(String name) {
        if (name == null) {
            return null;
        }
        String wanted = name.toLowerCase(Locale.ROOT);
        for (String key : catalogOfDBs.keySet()) {
            if (key.equalsIgnoreCase(wanted)) {
                return key;
            }
        }
        return null;
    }
}
