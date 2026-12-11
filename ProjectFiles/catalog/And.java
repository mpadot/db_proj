package catalog;

import java.util.List;

//Backend-side AND — true only if every child condition passes
public class And implements Condition {
	private final List<Condition> children;

	public And(List<Condition> children) {
		this.children = children;
	}

	@Override
	public boolean test(List<Object> tuple, List<Attribute> attributes) {
		for (Condition condition : children) {
			if (!condition.test(tuple, attributes)) {
				return false;
			}
		}
		return true;
	}
}
