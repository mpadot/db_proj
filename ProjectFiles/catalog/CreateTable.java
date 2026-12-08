package catalog;

import java.util.List;

public record CreateTable(String name, List<Attribute> attrs) {

	public String name() {
		// TODO Auto-generated method stub
		return name;
	}

	public List<Attribute> attrs() {
		return attrs;
	}
	
	 

}
