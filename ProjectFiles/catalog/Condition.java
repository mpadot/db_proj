package catalog;

import java.util.List;
import java.util.Objects;

public interface Condition {
	boolean test(List<Object> tuple, List<Attribute> attributes);
}

public class And implements Condition {
	private List<Condition> children; 
	
	public And(List<Condition> children) {
		this.children = children;
	}
	
	@Override
	public boolean test(List<Object> tuple, List<Attribute> attributes) {
		for (Condition c : children) {
			if (!c.test(tuple, attributes)) {
				return false;
			}
		}
		
		return true;
	}
}

public class Or implements Condition { 
	private List<Condition> children; 
	
	public Or(List<Condition> children) {
		this.children = children;
	}

	@Override
	public boolean test(List<Object> tuple, List<Attribute> attributes) {
		for (Condition c : children) {
			if (c.test(tuple, attributes)) {
				return true;
			}
		}
		return false;
	}
}

public class Comparison implements Condition {
	String attribute;
	String op;
	Object value; 
	
	public Comparison(String attribute, String op, Object value) {
		this.attribute = attribute;
		this.op = op;
		this.value = value;
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	@Override
	public boolean test(List<Object> tuple, List<Attribute> attributes) {
		Object tupleValue = null;
		for (int i = 0; i < attributes.size(); i++) {
			String attributeName = attributes.get(i).getName();
			if (attributeName.equals(this.attribute)) {
				tupleValue = tuple.get(i);
			}
		}
		
		if (op.equals("=")) {
			return Objects.equals(tupleValue, this.value);
		} 
		if (op.equals("!=")) {
			return !Objects.equals(tupleValue, this.value);
		}
		if (tupleValue == null || this.value == null) {
			return false;
		}
		
		int comparison = ((Comparable) tupleValue).compareTo(value);
		
		switch (op) {
			case "<":
				return comparison < 0;
			case "<=":
				return comparison <= 0;
			case ">":
				return comparison > 0;
			case ">=":
				return comparison >= 0;
		}
		
		return false;
	}
}

/*
 * a < 1 OR b < 2 AND c < 3
 * new OR(List.of(new Comparison("a", "<" 1), new And(List.of(new Comparison("b", "<", 2), new Comparison("c", "<", 3)))));
 *                                                                                                                        
 * if (where.test(tuple, attributes)) update values
 */ 
