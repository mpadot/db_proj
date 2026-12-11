package dataBaseEngine;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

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
	private Map<Object,Long>bst;

	public TableFile(CreateTable table) {
		this.tableFile = table.name() + ".txt";
		this.tableName = table.name();
		this.attributes = table.attrs();
		this.hasPrimaryKey = hasPrimaryKey();
		this.bytesPerEnity = bytesPerEntity();

		setHeader();
		this.currentOffset = headerOffset;
	}
	
	
	public List<Attribute> getAttributes() {
		return attributes;
	}


	public void setAttributes(List<Attribute> attributes) {
		this.attributes = attributes;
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
	
	public void rename(List<String> attributeNames) {
		if (attributeNames.size() != attributes.size()) {
			return;
		}
		
		for (int x = 0; x < attributeNames.size(); x++) {
			Attribute attribute = attributes.get(x);
			String attributeName = attributeNames.get(x);
			
			attribute.setName(attributeName);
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
			if (this.hasPrimaryKey()) {
				if (bst == null) {
			        bst = new TreeMap<>();
			    }
			    if (bst.containsKey(tuple.get(0))) {
			        return false;
			    }
				bst.put(tuple.get(0), currentOffset);
			}
			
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
   /**
    * 
    * 
    * @param this method takes in a primary key 
    * @return This method returns a list of tuples. This method return 1 tuple since its a key. This method returns null if the BTS doesn't have this key 
    
    */
	public List<Object> read(Object key)  {
		
		try (RandomAccessFile file = new RandomAccessFile(tableFile, "rw")) {
			if(bst==null||!bst.containsKey(key)) {
				return null;
			}
			
			long offset = bst.get(key);
			
			if (offset < headerOffset || offset >= file.length()) {
	            return null;
	        }
			file.seek(offset);
			long endOfRecord = file.getFilePointer()+ bytesPerEntity();
			List<Object>list = new ArrayList<>();
			
			while(file.getFilePointer()<endOfRecord) {
				
				
				  boolean exist = file.readBoolean();	
				  if(!exist) {
					  return null;
				  }
			
			
			for (Attribute attr : attributes) {
				
				Type columnType = attr.getType();
				switch (columnType) {
				case Text -> {
					
					byte[] buffer = new byte[100];
					file.readFully(buffer); // Reads all 100 bytes so the file pointer stays aligned

					int length = 0;
					while (length < buffer.length && buffer[length] != 0) {
					    length++;
					}

					String value = new String(buffer, 0, length, StandardCharsets.UTF_8);
					list.add(value);
					
				}
				case Integer -> {
					
					Integer attrInt = file.readInt();
					list.add(attrInt);
					
					
				}
				case Float -> {
					
					Float attrifloat = file.readFloat();
					list.add(attrifloat);
					
					
				}
				default        -> throw new IllegalStateException("Unexpected value: ");
			}
			}

			
			
			
			
			}
			 return list;
		  
			
		} catch (FileNotFoundException e) {
			// TODO Auto-generated catch block
			
		} catch (IOException e) {
			
			
		} 
		
		// Just until I figure this out
		return null;
	}
	/**
	    * 
	    * 
	    * @param This function is called when there is no primary key and we are reading the tuples in order 
	    * @return This function returns a List of tuples which is implemented as a 2d array since a tuple is a list here
	    */
	public List<List<Object>> read() {
    try (RandomAccessFile file = new RandomAccessFile(tableFile, "rw")) {
			List<List<Object>> list_of_Tuples  = new ArrayList<>();
			
			if(headerOffset==file.length()) { 
				return null;
					
			}
			file.seek(headerOffset);
			
			while(file.getFilePointer()<currentOffset) {
				List<Object>list = new ArrayList<>();
			long offset = file.getFilePointer(); 	
			boolean exist = file.readBoolean();
			if(!exist) {
				file.seek(file.getFilePointer()+getRecordOffset()-1);
				//because I read the boolean 
				continue;
			}
			for (Attribute attr : attributes) {
				
				Type columnType = attr.getType();
				switch (columnType) {
				case Text -> {
					
					byte[] buffer = new byte[100];
					file.readFully(buffer); // Reads all 100 bytes so the file pointer stays aligned

					int length = 0;
					while (length < buffer.length && buffer[length] != 0) {
					    length++;
					}

					String value = new String(buffer, 0, length, StandardCharsets.UTF_8);
					list.add(value);
					
				}
				case Integer -> {
					
					Integer attrInt = file.readInt();
					list.add(attrInt);
					
					
				}
				case Float -> {
					
					Float attrifloat = file.readFloat();
					list.add(attrifloat);
					
					
				}
				default        -> throw new IllegalStateException("Unexpected value: ");
			}
			}

			
			list_of_Tuples.add(list);
			
			
			}
			 return list_of_Tuples;
			
		} catch (FileNotFoundException e) {
			// TODO Auto-generated catch block
			
		} catch (IOException e) {
			
			
		}
	return null; 
       
    
		}
	
	public Map<String, Object> cleanUpObject(Map<String, Object> data) {
		Set<String> attributeNames = data.keySet();
        Set<String> actualAttributeNames = this.attributes.stream().map(a -> a.getName()).collect(Collectors.toSet());
        
        attributeNames.retainAll(actualAttributeNames);
        
        return data.entrySet()
        		.stream()
        		.filter(a -> attributeNames.contains(a.getKey()))
        		.collect(Collectors.toMap(x-> x.getKey(), x -> x.getValue()));
	}
	
	/**
	 * 
	 * @param The string represents the attribute name and the Object represents the literal value 
	 */

	void update(Map<String, Object> attributes, Map<String, Object> filterMap) {
		
		if (attributes==null) {
			return;
		}
		
		attributes = cleanUpObject(attributes);
		filterMap = cleanUpObject(filterMap);
		
		
        List<List<Object>> tuples = read();
		
		List<List<Object>> modifiedTuples = tuples.stream()
				.filter(x -> true)
				.map(x -> x)
				.collect(Collectors.toList());
		
	
		// save
		
	
		
	}

	void delete(long offset) {

	}
}