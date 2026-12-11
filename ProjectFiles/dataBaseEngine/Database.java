package dataBaseEngine;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

//One database = a folder of table files + a map of table name -> TableFile.
//Used to NPE because the map never got created, so I fixed that.
public class Database {

    private String name;
    private final Map<String, TableFile> tables;
    private final File directory;

    public Database(String name, File directory) {
        this.name = name;
        this.directory = directory;
        //Gotta actually init the map or hasTable/getTable blow up
        this.tables = new LinkedHashMap<>();
        if (directory != null) {
            directory.mkdirs();
        }
    }

    public Database(String name) {
        this(name, new File("data", name.toLowerCase(Locale.ROOT)));
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    //Where this DB's .txt / .bst files live
    public File getDirectory() {
        return directory;
    }

    public boolean hasTable(String tableName) {
        return findTableKey(tableName) != null;
    }

    public TableFile getTable(String tableName) {
        String key = findTableKey(tableName);
        return key == null ? null : tables.get(key);
    }

    public void addTable(TableFile table) {
        tables.put(table.getTableName().toLowerCase(Locale.ROOT), table);
    }

    public void removeTable(String tableName) {
        String key = findTableKey(tableName);
        if (key != null) {
            tables.remove(key);
        }
    }

    public List<TableFile> getTables() {
        return new ArrayList<>(tables.values());
    }

    public Collection<TableFile> tables() {
        return tables.values();
    }

    //Names are case-insensitive so Student and student are the same table
    private String findTableKey(String tableName) {
        if (tableName == null) {
            return null;
        }
        String wanted = tableName.toLowerCase(Locale.ROOT);
        for (String key : tables.keySet()) {
            if (key.equalsIgnoreCase(wanted)) {
                return key;
            }
        }
        return null;
    }
}
