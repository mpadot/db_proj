package test;



import static org.junit.Assert.*;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import catalog.Attribute;
import catalog.CreateTable;
import catalog.Insertion;
import catalog.Type;
import dataBaseEngine.TableFile;
public class TableFileTest{
	
	private TableFile file;
	private List<Attribute>attri= new ArrayList<>();
	private RandomAccessFile File;
	private List<Object>insert= new ArrayList<>();
	private List<Object>insert2= new ArrayList<>();
	
	@Before
	public void setUp() {
		
		Attribute  integer= new Attribute(Type.Integer,true,"age");
		Attribute  text= new Attribute(Type.Text,false,"name");
		Attribute  floats= new Attribute(Type.Float,false,"gpa");
		String name = "TableName";
		attri.add(integer);
		attri.add(text);
		attri.add(floats);
		file = new TableFile(new CreateTable(name,attri));
		insert.add(17);
		insert.add("Madison");
		insert.add((float)3.5);
		insert2.add(29);
		insert2.add("Harrison");
		insert2.add((float)4.5);
	}
	
	
	@Test
	public void testHeader() {
		
		try {
			System.out.println("Header Line "+file.headerLine());
			assertEquals("3 age Integer 4 name Text 100 gpa Float 4",file.headerLine());
			
		} catch (IOException e) {
			System.out.println("Io");
             
	}
	}
	@Test
	public void testRead() throws IOException {
	    file.insert(new Insertion(insert));

	     List<List<Object>> rows = file.read();
      System.out.println(rows.toString());
	    assertEquals(1, rows.size());
	    assertEquals(List.of(17, "Madison", 3.5f), rows.get(0));
	}
	
	@Test
	public void testRecordSize() {
		assertEquals(109,file.getRecordOffset());
	}
	
	
	
	@Test
	public void RAFSizetest() {
		
		try {
			assertEquals(true,file.insert(new Insertion(insert)));
			
			assertTrue(file.insert(new Insertion(insert2)));
			List<Object> fetched2 = file.read(29);
		    assertNotNull(fetched2);
		    assertEquals(29, fetched2.get(0));
		    assertEquals("Harrison", fetched2.get(1));
		    assertEquals((float) 4.5, (float) fetched2.get(2), 0.001f);
			assertEquals(file.getFileLength(),file.getCurrentOffset());
		} catch (IOException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
		
		
	}
	
	@After
	public void tearDown() throws IOException {
	    Files.deleteIfExists(Paths.get("TableName.txt"));
	}
	
	@Test
	public void hasPrimaryKey() {
		assertEquals(true,file.PrimaryKey());
		
	}
	
	
	
}
