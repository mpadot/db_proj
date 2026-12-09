package dataBaseEngine;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import catalog.Attribute;
import catalog.CreateTable;
import catalog.Insertion;
import catalog.Type;

public class TableFile {
	private String tableFile;
	private String tableName;
	private long recordOffset;
	private List<Attribute> attributes;
	private long bytesPerEnity;
	private boolean hasPrimaryKey;
	private int attributeSize;
	private long headerOffset = 0;
	private long currentOffset;

	public TableFile(CreateTable table) {
		this.tableFile = table.name() + ".txt";
		this.tableName = table.name();
		this.attributes = table.attrs();
		this.hasPrimaryKey = hasPrimaryKey();
		this.bytesPerEnity = bytesPerEntity();

		setHeader();
		this.currentOffset = headerOffset;
	}
	
	public long getFileLength() {
	    File f = new File(tableFile);
	    System.out.println(f.length());
	    return f.exists() ? f.length() : 0L;
	}
	public void setHeader() {
		try (RandomAccessFile file = new RandomAccessFile(tableFile, "rw")) {
			file.writeInt(tableSize());

			for (Attribute attr : attributes) {
				file.writeBytes(attr.toHeaderLine() + '\n');
			}

			headerOffset = file.getFilePointer();
		} catch (IOException e) {
			e.printStackTrace();
		}
	}

	public String headerLine() throws IOException {
		try (RandomAccessFile file = new RandomAccessFile(tableFile, "r")) {
			file.seek(0);

			StringBuilder header = new StringBuilder();
			System.out.println(headerOffset);

			header.append(file.readInt());
			for (Attribute attr : attributes) {
				header.append(file.readLine());
			}

			return header.toString();
		}
	}

	public String FileRead() throws IOException {
		try (RandomAccessFile file = new RandomAccessFile(tableFile, "r")) {
			file.seek(0);

			StringBuilder header = new StringBuilder();
			header.append(file.readInt());
			for (Attribute attr : attributes) {
				header.append(file.readLine());
			}

			return header.toString();
		}
	}

	public int tableSize() {
		return attributes.size();
	}

	public boolean PrimaryKey() {
		return hasPrimaryKey;
	}

	// I wrote this method expecting the first attribute to decide if the table has a primary key or not
	public void setPrimaryKey(boolean hasPrimaryKey) {
		this.hasPrimaryKey = hasPrimaryKey;
	}

	private boolean hasPrimaryKey() {
		for (Attribute attr : attributes) {
			return attr.isPrimarykey();
		}
		return false;
	}

	private long byteForHeader() {
		return headerOffset;
	}

	// Expected to return the accumulation of all attributes plus 1 byte for the active/deleted flag
	private long bytesPerEntity() {
		long totalBytes = 0;

		for (Attribute attr : attributes) {
			totalBytes += attr.btyeAllocation();
		}

		return totalBytes + 1;
	}

	public String getTableFile() {
		return tableFile;
	}

	public long getRecordOffset() {
		return bytesPerEntity();
	}

	public boolean insert(Insertion row) throws IOException {
		List<Object> tuple = row.insert();

		if (tuple.size() != attributes.size()) {
			return false;
		}
		for (int x = 0; x < tuple.size(); x++) {
			String insertTuple = tuple.get(x).getClass().getSimpleName();
			Type type = attributes.get(x).getType();
			if (!sameType(type, insertTuple)) {
				return false;
			}
		}

		for (Object item : tuple) {
			System.out.println(item);
		}

		try (RandomAccessFile file = new RandomAccessFile(tableFile, "rw")) {
			file.seek(currentOffset);
			file.writeBoolean(true); // 1-byte active flag (matches the +1 in bytesPerEntity)

			for (int x = 0; x < tuple.size(); x++) {
				System.out.println(tuple.get(x));
				switch (tuple.get(x)) {
					case String s -> {
						byte[] stringAttribute = Arrays.copyOf(s.getBytes(StandardCharsets.UTF_8), 100);
						file.write(stringAttribute);
					}
					case Integer i -> file.writeInt(i);
					case Number n  -> file.writeFloat(n.floatValue());
					default        -> throw new IllegalStateException("Unexpected value: " + tuple.get(x));
				}
			}

			currentOffset = file.getFilePointer();
		}

		return true;
	}

	public long getHeaderOffset() {
		return headerOffset;
	}

	public void setHeaderOffset(long headerOffset) {
		this.headerOffset = headerOffset;
	}

	public long getCurrentOffset() {
		System.out.println(currentOffset);
		return currentOffset;
	}

	public void setCurrentOffset(long currentOffset) {
		this.currentOffset = currentOffset;
	}

	public void setRecordOffset(long recordOffset) {
		this.recordOffset = recordOffset;
	}

	// Helper method to see if a record attribute is the same type
	private boolean sameType(Type type, String typename) {
		switch (type.name()) {
			case "Integer" -> {
				if (!typename.equals("Integer")) return false;
			}
			case "Text" -> {
				if (!typename.equals("String")) return false;
			}
			case "Float" -> {
				if (!typename.equals("Float") && !typename.equals("Double")) return false;
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	public Record read(long offset) {
		// Just until I figure this out
		return null;
	}

	void update(long offset, Record r) {

	}

	void delete(long offset) {

	}
}