package catalog;

import java.util.List;

//Backend-side OR — true if any child condition passes
public class Or implements Condition {
	private final List<Condition> children;

	public Or(List<Condition> children) {
		this.children = children;
	}

	@Override
	public boolean test(List<Object> tuple, List<Attribute> attributes) {
		for (Condition condition : children) {
			if (condition.test(tuple, attributes)) {
				return true;
			}
		}
		return false;
	}
}
