package catalog;

import java.util.List;

public interface Condition {
	boolean test(List<Object> tuple, List<Attribute> attributes);
}
