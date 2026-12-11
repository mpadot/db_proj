package catalog;

public class Attribute {
	
    
    boolean isPrimarykey;
	private Type type;
	private String name;
	
    
	public Attribute(Type type,boolean primaryKey,String name) {
		this.type= type;
		this.isPrimarykey= primaryKey;
		this.name =name;
		
	}
	//What we write into the table file header. PRIMARY tag is so reload knows about the key.
	public String toHeaderLine() {
	    String line = " " + name + " " + type + " " + btyeAllocation();
	    if (isPrimarykey) {
	        line += " PRIMARY";
	    }
	    return line;
	}
	
	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public Type getType() {
		return type;
	}

	public void setType(Type type) {
		this.type = type;
	}

	public boolean isPrimarykey() {
		return isPrimarykey;
	}

	public void setPrimarykey(boolean isPrimarykey) {
		this.isPrimarykey = isPrimarykey;
	}

	public long btyeAllocation() {
		
		
		 switch(type) {
	      case Text:
	        return 100;
	       
	      case Integer:
	         return 4;
	        
	      case Float:
	       return 4;
	    }
		 
		 
		 return 0;
		 }

	@Override
	public String toString() {
		
		return "";
	}
	
	
	
	
	

}
