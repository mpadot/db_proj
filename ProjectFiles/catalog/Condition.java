package catalog;

import java.util.List;

//Harrison's backend condition interface (separate from my parser.Condition)
public interface Condition {
	boolean test(List<Object> tuple, List<Attribute> attributes);
}
