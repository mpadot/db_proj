package dataBaseEngine;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import catalog.Attribute;
import catalog.CreateTable;
import catalog.Insertion;
import catalog.Type;

//One table on disk: header + fixed-size rows in a .txt file, and a .bst if there's a PK.
//Built on Harrison's insert/read layout, plus update/delete/openExisting so the front end can run.
public class TableFile {
    private final File tablePath;
    private final File bstPath;
    private String tableName;
    private List<Attribute> attributes;
    private long bytesPerEntity;
    private boolean hasPrimaryKey;
    private int primaryKeyIndex;
    private long headerOffset;
    private long currentOffset;
    private BSTIndex bst;

    public TableFile(CreateTable table) {
        this(new File("."), table);
    }

    //Brand new table — write the header and start an empty BST if needed
    public TableFile(File directory, CreateTable table) {
        this.tableName = table.name();
        this.attributes = new ArrayList<>(table.attrs());
        this.tablePath = new File(directory, tableName + ".txt");
        this.bstPath = new File(directory, tableName + ".bst");
        this.hasPrimaryKey = detectPrimaryKey();
        this.primaryKeyIndex = findPrimaryKeyIndex();
        this.bytesPerEntity = computeBytesPerEntity();
        directory.mkdirs();
        writeHeader();
        this.currentOffset = headerOffset;
        if (hasPrimaryKey) {
            this.bst = new BSTIndex(bstPath);
        }
    }

    //Reload a table that already exists under data/<db>/ (used on startup)
    public static TableFile openExisting(File directory, String tableName) throws IOException {
        File tablePath = new File(directory, tableName + ".txt");
        if (!tablePath.exists()) {
            throw new IOException("Missing table file: " + tablePath.getPath());
        }
        TableFile table = new TableFile(directory, tableName, true);
        return table;
    }

    //Private load path — read the header, don't wipe the file
    private TableFile(File directory, String tableName, boolean loadExisting) throws IOException {
        this.tableName = tableName;
        this.tablePath = new File(directory, tableName + ".txt");
        this.bstPath = new File(directory, tableName + ".bst");
        this.attributes = new ArrayList<>();
        readHeader();
        this.hasPrimaryKey = detectPrimaryKey();
        this.primaryKeyIndex = findPrimaryKeyIndex();
        this.bytesPerEntity = computeBytesPerEntity();
        this.currentOffset = tablePath.length();
        if (hasPrimaryKey) {
            this.bst = new BSTIndex(bstPath);
            //If the .bst is empty but the table has rows, rebuild the index from a scan
            if (bst.inOrderOffsets().isEmpty() && currentOffset > headerOffset) {
                rebuildBstFromScan();
            }
        }
    }

    public String getTableName() {
        return tableName;
    }

    public List<Attribute> getAttributes() {
        return attributes;
    }

    public void setAttributes(List<Attribute> attributes) {
        this.attributes = attributes;
        this.hasPrimaryKey = detectPrimaryKey();
        this.primaryKeyIndex = findPrimaryKeyIndex();
        this.bytesPerEntity = computeBytesPerEntity();
    }

    public boolean PrimaryKey() {
        return hasPrimaryKey;
    }

    public int getPrimaryKeyIndex() {
        return primaryKeyIndex;
    }

    public BSTIndex getBst() {
        return bst;
    }

    public File getTablePath() {
        return tablePath;
    }

    public long getHeaderOffset() {
        return headerOffset;
    }

    public long getCurrentOffset() {
        return currentOffset;
    }

    public long getRecordOffset() {
        return bytesPerEntity;
    }

    public long getFileLength() {
        return tablePath.exists() ? tablePath.length() : 0L;
    }

    //Same number of names as columns, then rewrite the header so it sticks on disk
    public void rename(List<String> attributeNames) {
        if (attributeNames.size() != attributes.size()) {
            throw new IllegalArgumentException("RENAME requires exactly " + attributes.size() + " attribute names");
        }
        for (int i = 0; i < attributeNames.size(); i++) {
            attributes.get(i).setName(attributeNames.get(i));
        }
        rewriteHeaderPreservingData();
    }

    //Pretty text for DESCRIBE
    public String describe() {
        StringBuilder builder = new StringBuilder();
        builder.append("Table ").append(tableName).append(" (").append(attributes.size()).append(" attributes)");
        builder.append(System.lineSeparator());
        for (Attribute attribute : attributes) {
            builder.append("  ")
                    .append(attribute.getName())
                    .append(" ")
                    .append(attribute.getType().name().toUpperCase(Locale.ROOT));
            if (attribute.isPrimarykey()) {
                builder.append(" PRIMARY KEY");
            }
            builder.append(System.lineSeparator());
        }
        return builder.toString().trim();
    }

    //Appends a row. Returns false on bad arity/domain/null key/duplicate PK instead of throwing.
    public boolean insert(Insertion row) throws IOException {
        List<Object> tuple = coerceTuple(row.insert());
        if (tuple.size() != attributes.size()) {
            return false;
        }
        for (int i = 0; i < tuple.size(); i++) {
            if (!compatibleType(attributes.get(i).getType(), tuple.get(i))) {
                return false;
            }
        }
        if (hasPrimaryKey) {
            Object key = tuple.get(primaryKeyIndex);
            if (key == null) {
                return false;
            }
            if (bst.contains(key)) {
                return false;
            }
        }

        try (RandomAccessFile file = new RandomAccessFile(tablePath, "rw")) {
            file.seek(currentOffset);
            long recordOffset = currentOffset;
            file.writeBoolean(true);
            writeValues(file, tuple);
            currentOffset = file.getFilePointer();
            if (hasPrimaryKey) {
                bst.insert(tuple.get(primaryKeyIndex), recordOffset);
            }
        }
        return true;
    }

    //PK lookup: BST -> offset -> read that record
    public List<Object> read(Object key) {
        if (!hasPrimaryKey || bst == null) {
            return null;
        }
        Long offset = bst.find(key);
        if (offset == null) {
            return null;
        }
        try {
            return readAtOffset(offset.longValue());
        } catch (IOException exception) {
            return null;
        }
    }

    //All active rows (BST in-order when there's a PK, otherwise just scan the file)
    public List<List<Object>> read() {
        try {
            List<List<Object>> rows = new ArrayList<>();
            for (long offset : activeOffsets()) {
                List<Object> row = readAtOffset(offset);
                if (row != null) {
                    rows.add(row);
                }
            }
            return rows;
        } catch (IOException exception) {
            return null;
        }
    }

    //Same as read() but keyed by attribute name so SelectExecutor is happy
    public List<Map<String, Object>> readRowsAsMaps() throws IOException {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (long offset : activeOffsets()) {
            List<Object> values = readAtOffset(offset);
            if (values == null) {
                continue;
            }
            rows.add(toMap(values));
        }
        return rows;
    }

    //Helpers the command processor uses for UPDATE/DELETE without living inside this class
    public List<Long> listActiveOffsets() throws IOException {
        return activeOffsets();
    }

    public List<Object> readRowAt(long offset) throws IOException {
        return readAtOffset(offset);
    }

    public Map<String, Object> rowMap(List<Object> values) {
        return toMap(values);
    }

    //Overwrite a row in place and keep the BST honest if the key changed
    public void replaceRow(long offset, List<Object> oldValues, List<Object> newValues) throws IOException {
        Object oldKey = hasPrimaryKey ? oldValues.get(primaryKeyIndex) : null;
        if (hasPrimaryKey) {
            Object newKey = newValues.get(primaryKeyIndex);
            if (newKey == null) {
                throw new IllegalArgumentException("Primary key cannot be null");
            }
            if (!keysEqual(oldKey, newKey) && bst.contains(newKey)) {
                throw new IllegalArgumentException("Duplicate primary key: " + newKey);
            }
        }
        writeAtOffset(offset, newValues);
        if (hasPrimaryKey) {
            Object newKey = newValues.get(primaryKeyIndex);
            if (!keysEqual(oldKey, newKey)) {
                bst.delete(oldKey);
                bst.insert(newKey, offset);
            }
        }
    }

    //Soft-delete: flip the active flag, and pull the key out of the BST
    public void deleteAt(long offset, List<Object> values) throws IOException {
        markDeleted(offset);
        if (hasPrimaryKey && values != null) {
            bst.delete(values.get(primaryKeyIndex));
        }
    }

    public int findAttributeIndex(String name) {
        for (int i = 0; i < attributes.size(); i++) {
            if (attributes.get(i).getName().equalsIgnoreCase(name)) {
                return i;
            }
        }
        return -1;
    }

    public Object coerceAttributeValue(String attributeName, Object value) {
        int index = findAttributeIndex(attributeName);
        if (index < 0) {
            throw new IllegalArgumentException("Unknown attribute: " + attributeName);
        }
        Object coerced = coerceValue(attributes.get(index).getType(), value);
        if (!compatibleType(attributes.get(index).getType(), coerced)) {
            throw new IllegalArgumentException("Domain error for attribute: " + attributeName);
        }
        return coerced;
    }

    //Nuke the data file and the BST file (full table drop)
    public void destroy() throws IOException {
        if (tablePath.exists() && !tablePath.delete()) {
            throw new IOException("Could not delete table file: " + tablePath.getPath());
        }
        if (bstPath.exists() && !bstPath.delete()) {
            throw new IOException("Could not delete BST file: " + bstPath.getPath());
        }
    }

    //On save, make sure the .bst matches what's actually in the table file
    public void flushIndex() throws IOException {
        if (hasPrimaryKey) {
            rebuildBstFromScan();
        }
    }

    public String headerLine() throws IOException {
        StringBuilder header = new StringBuilder();
        header.append(attributes.size());
        for (Attribute attr : attributes) {
            header.append(attr.toHeaderLine());
        }
        return header.toString().replace('\n', ' ').trim();
    }

    //PK tables: walk the BST. No PK: just walk the file skipping deleted rows.
    private List<Long> activeOffsets() throws IOException {
        if (hasPrimaryKey && bst != null) {
            return bst.inOrderOffsets();
        }
        List<Long> offsets = new ArrayList<>();
        try (RandomAccessFile file = new RandomAccessFile(tablePath, "r")) {
            long position = headerOffset;
            while (position + bytesPerEntity <= file.length()) {
                file.seek(position);
                boolean active = file.readBoolean();
                if (active) {
                    offsets.add(Long.valueOf(position));
                }
                position += bytesPerEntity;
            }
        }
        return offsets;
    }

    private List<Object> readAtOffset(long offset) throws IOException {
        try (RandomAccessFile file = new RandomAccessFile(tablePath, "r")) {
            if (offset < headerOffset || offset >= file.length()) {
                return null;
            }
            file.seek(offset);
            boolean active = file.readBoolean();
            if (!active) {
                return null;
            }
            return readValues(file);
        }
    }

    private void writeAtOffset(long offset, List<Object> values) throws IOException {
        try (RandomAccessFile file = new RandomAccessFile(tablePath, "rw")) {
            file.seek(offset);
            file.writeBoolean(true);
            writeValues(file, values);
        }
    }

    private void markDeleted(long offset) throws IOException {
        try (RandomAccessFile file = new RandomAccessFile(tablePath, "rw")) {
            file.seek(offset);
            file.writeBoolean(false);
        }
    }

    private void writeHeader() {
        try (RandomAccessFile file = new RandomAccessFile(tablePath, "rw")) {
            file.setLength(0);
            file.writeInt(attributes.size());
            for (Attribute attr : attributes) {
                file.writeBytes(attr.toHeaderLine() + '\n');
            }
            headerOffset = file.getFilePointer();
        } catch (IOException exception) {
            throw new IllegalStateException("Could not write table header", exception);
        }
    }

    private void readHeader() throws IOException {
        try (RandomAccessFile file = new RandomAccessFile(tablePath, "r")) {
            int count = file.readInt();
            attributes.clear();
            for (int i = 0; i < count; i++) {
                String line = file.readLine();
                if (line == null) {
                    throw new IOException("Truncated table header");
                }
                attributes.add(parseHeaderAttribute(line.trim()));
            }
            headerOffset = file.getFilePointer();
        }
    }

    private Attribute parseHeaderAttribute(String line) {
        // format: " name Type size" optionally with PRIMARY at end of original; we store name type size
        String[] parts = line.trim().split("\\s+");
        if (parts.length < 3) {
            throw new IllegalStateException("Invalid header attribute line: " + line);
        }
        String name = parts[0];
        Type type = Type.valueOf(parts[1]);
        boolean primary = parts.length >= 4 && parts[3].equalsIgnoreCase("PRIMARY");
        // Also encode PK by checking a trailing marker written in toHeaderLine if present
        if (line.toUpperCase(Locale.ROOT).contains(" PRIMARY")) {
            primary = true;
        }
        return new Attribute(type, primary, name);
    }

    //RENAME changes the header names — scoop up the rows, rewrite header, put them back
    private void rewriteHeaderPreservingData() {
        try {
            List<List<Object>> rows = scanAllActiveRows();
            writeHeader();
            currentOffset = headerOffset;
            if (hasPrimaryKey) {
                if (bstPath.exists()) {
                    bstPath.delete();
                }
                bst = new BSTIndex(bstPath);
            }
            for (List<Object> row : rows) {
                insert(new Insertion(row));
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Could not rewrite table header", exception);
        }
    }

    private List<List<Object>> scanAllActiveRows() throws IOException {
        List<List<Object>> rows = new ArrayList<>();
        try (RandomAccessFile file = new RandomAccessFile(tablePath, "r")) {
            long position = headerOffset;
            while (position + bytesPerEntity <= file.length()) {
                file.seek(position);
                boolean active = file.readBoolean();
                if (active) {
                    rows.add(readValues(file));
                }
                position += bytesPerEntity;
            }
        }
        return rows;
    }

    private void rebuildBstFromScan() throws IOException {
        bst.clear();
        try (RandomAccessFile file = new RandomAccessFile(tablePath, "r")) {
            long position = headerOffset;
            while (position + bytesPerEntity <= file.length()) {
                file.seek(position);
                boolean active = file.readBoolean();
                if (active) {
                    List<Object> values = readValues(file);
                    bst.insert(values.get(primaryKeyIndex), position);
                }
                position += bytesPerEntity;
            }
        }
    }

    private void writeValues(RandomAccessFile file, List<Object> tuple) throws IOException {
        for (int i = 0; i < tuple.size(); i++) {
            Object value = tuple.get(i);
            switch (attributes.get(i).getType()) {
                case Text -> {
                    String text = value == null ? "" : String.valueOf(value);
                    byte[] bytes = Arrays.copyOf(text.getBytes(StandardCharsets.UTF_8), 100);
                    file.write(bytes);
                }
                case Integer -> file.writeInt(((Number) value).intValue());
                case Float -> file.writeFloat(((Number) value).floatValue());
            }
        }
    }

    private List<Object> readValues(RandomAccessFile file) throws IOException {
        List<Object> values = new ArrayList<>();
        for (Attribute attribute : attributes) {
            switch (attribute.getType()) {
                case Text -> {
                    byte[] buffer = new byte[100];
                    file.readFully(buffer);
                    int length = 0;
                    while (length < buffer.length && buffer[length] != 0) {
                        length++;
                    }
                    values.add(new String(buffer, 0, length, StandardCharsets.UTF_8));
                }
                case Integer -> values.add(Integer.valueOf(file.readInt()));
                case Float -> values.add(Float.valueOf(file.readFloat()));
            }
        }
        return values;
    }

    private Map<String, Object> toMap(List<Object> values) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (int i = 0; i < attributes.size(); i++) {
            row.put(attributes.get(i).getName(), values.get(i));
        }
        return row;
    }

    //Lexer/parser give Integer/Double/String — bend them into what the column type wants
    private List<Object> coerceTuple(List<Object> values) {
        List<Object> coerced = new ArrayList<>();
        for (int i = 0; i < values.size() && i < attributes.size(); i++) {
            coerced.add(coerceValue(attributes.get(i).getType(), values.get(i)));
        }
        if (values.size() > attributes.size()) {
            for (int i = attributes.size(); i < values.size(); i++) {
                coerced.add(values.get(i));
            }
        }
        return coerced;
    }

    private Object coerceValue(Type type, Object value) {
        if (value == null) {
            return null;
        }
        switch (type) {
            case Integer:
                if (value instanceof Number) {
                    return Integer.valueOf(((Number) value).intValue());
                }
                return value;
            case Float:
                if (value instanceof Number) {
                    return Float.valueOf(((Number) value).floatValue());
                }
                return value;
            case Text:
                return String.valueOf(value);
            default:
                return value;
        }
    }

    private boolean compatibleType(Type type, Object value) {
        if (value == null) {
            return false;
        }
        switch (type) {
            case Integer:
                return value instanceof Integer;
            case Float:
                return value instanceof Float || value instanceof Double || value instanceof Integer;
            case Text:
                return value instanceof CharSequence;
            default:
                return false;
        }
    }

    //Old version returned on the first attribute only — that was wrong if PK wasn't column 0
    private boolean detectPrimaryKey() {
        for (Attribute attribute : attributes) {
            if (attribute.isPrimarykey()) {
                return true;
            }
        }
        return false;
    }

    private int findPrimaryKeyIndex() {
        for (int i = 0; i < attributes.size(); i++) {
            if (attributes.get(i).isPrimarykey()) {
                return i;
            }
        }
        return -1;
    }

    private boolean keysEqual(Object left, Object right) {
        return BSTIndex.compareKeys(left, right) == 0;
    }

    private long computeBytesPerEntity() {
        long total = 1;
        for (Attribute attribute : attributes) {
            total += attribute.btyeAllocation();
        }
        return total;
    }
}
