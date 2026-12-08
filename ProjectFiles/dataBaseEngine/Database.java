package dataBaseEngine;

import java.util.List;
import java.util.Map;

public class Database {
	
	private String name;
	private List<TableFile>listOfTable;
	private Map<String ,TableFile>tables;
	public String getName() {
		return name;
	}
	
	public Database(String name) {
		
		this.name = name;
		
	}

	public void setName(String name) {
		this.name = name;
	}
	//Evoke this before you evoke getTable 
	public boolean hasTable(String name) {
		
		return tables.containsKey(name);
	}
	public TableFile getTable(String name ) {
		
		return tables.get(name);
	}
	public List<TableFile> getTables() {
		return listOfTable;
	}
	
	
}
