package dataBaseEngine;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class Database {

    private String name;
    private final Map<String, TableFile> tables;
    private final File directory;

    public Database(String name, File directory) {
        this.name = name;
        this.directory = directory;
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
