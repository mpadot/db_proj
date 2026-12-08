package dataBaseEngine;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.List;

import catalog.Attribute;
import catalog.CreateTable;

public class TableFile {
	private String tableFile;
	private String tableName;
	private long recordOffset;
	private List<Attribute>attributes;
	private long bytesPerEnity;
	private boolean hasPrimaryKey;
	private int attributeSize;
	private long headerOffset;
	private RandomAccessFile file;
	
	
	
	public TableFile(CreateTable table) {
		
		this.tableFile = table.name()+".txt";
		this.tableName = table.name();
		this.attributes= table.attrs();
	    this.hasPrimaryKey=  hasPrimaryKey();
	  
	    setHeader(file);
	   
	}
	public void setHeader(RandomAccessFile file)  {
		
		
		  try {
			   file = new RandomAccessFile(tableFile, "rw");
				
					file.writeInt(tableSize());
					
					
					for(Attribute attr:attributes) {
						
						file.writeBytes(attr.toHeaderLine()+'\n');
					
				}
					headerOffset= file.getFilePointer();
		    }catch (FileNotFoundException e) {
				
		         System.out.println("File not found");
			} catch (IOException e) {
				// TODO Auto-generated catch block
				
				e.printStackTrace();
			}
		   try {
			file.close();
		} catch (IOException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
		}
		
		
	
	
	public String headerLine(RandomAccessFile file) throws IOException {
		 file = new RandomAccessFile(tableFile, "rw");
		 file.seek(0);
		
		StringBuilder header = new StringBuilder();
		
		System.out.println(headerOffset);
	
			header.append(file.readInt());
			for(Attribute attr:attributes) {
				
				header.append(file.readLine());
			
		}
			
			
		file.close();
		return header.toString();
		
		
		
	}
	
	public int tableSize() {
		
		return attributes.size();
	}
	
	
	public boolean PrimaryKey() {
		return hasPrimaryKey;
	}

	
	//I wrote this method expecting the first attribute to be to decide if the table has a primary key or not 
	public void setPrimaryKey(boolean hasPrimaryKey) {
		this.hasPrimaryKey = hasPrimaryKey;
	}

	private boolean hasPrimaryKey() {
		
      for(Attribute attr:attributes) {
			
			return attr.isPrimarykey();
		
		}
      
      return false;
		
	}
	private long byteForHeader() {
		
		//
		
		return 0;
		
	}
	
	// this is expected to return a accumulation of all the attributes  in this table for example if the type is text , Integer , Float then this method should return 208 bytes 
	
	private long bytesPerEntity() {
		
		long btyesPerEnity=0;
		
		for(Attribute attr:attributes) {
			
			btyesPerEnity+=attr.btyeAllocation();
		}
		
		return btyesPerEnity;
		
	}
	public String getTableFile() {
		return tableFile;
	}
	public long getRecordOffset() {
		return bytesPerEntity();
	}
	public long insert(Record r) {
		
		//Just until I figure out what is going on here 
		
		//this where the next record should start on the next insertion
		return headerOffset+getRecordOffset();
	}                  // returns offset
    public Record read(long offset) {
    	
    	
    	//Just until I figure this out 
    	return null;
    	
    }
    void update(long offset, Record r) {
    	
    	
    	
    }
    void delete(long offset) {
    	
    	
    	
    }
}
