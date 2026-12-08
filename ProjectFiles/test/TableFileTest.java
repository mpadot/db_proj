package test;


import static org.junit.Assert.*;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import catalog.Attribute;
import catalog.CreateTable;
import catalog.Type;
import dataBaseEngine.TableFile;
public class TableFileTest{
	
	private TableFile file;
	private List<Attribute>attri= new ArrayList<>();
	private RandomAccessFile File;
	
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
		
		
	}
	
	@Test
	public void testHeader() {
		
		try {
			System.out.println("Header Line "+file.headerLine(File));
			assertEquals("3 age Integer 4 name Text 100 gpa Float 4",file.headerLine(File));
			
		} catch (IOException e) {
			System.out.println("Io");
             
	}
	}
	
	@Test
	public void testRecordSize() {
		assertEquals(108,file.getRecordOffset());
	}
	@Test
	
	public void testInsert() {
		
		assertEquals(155,file.insert(null));
	}
	
	@Test
	public void hasPrimaryKey() {
		assertEquals(true,file.PrimaryKey());
		
	}
	
	
	
}
