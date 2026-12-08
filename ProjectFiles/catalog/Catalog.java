package catalog;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dataBaseEngine.Database;
import dataBaseEngine.TableFile;

public class Catalog {
	
	Map<String,Database>catalogOfDBs;
	Database currentDB;

	
	public Catalog() {
		
		catalogOfDBs= new HashMap();
		
	}
	public boolean hasDB(String name) {
		
		return catalogOfDBs.containsKey(name);
	}
	
	
	public  void createDatabase(String name) {
		catalogOfDBs.put(name, new Database(name));
		
	}
	//check if this is null in the main program 
	public  Database use(String name) {
		
		Database database = catalogOfDBs.get(name);
		
		return database;
		
		
		
	}
	TableFile getTable(String name) {
	    	
	    	return null;
	    	} 

}
