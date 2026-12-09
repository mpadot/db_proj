package exec;

import java.util.Map;

import parser.Condition;

//Evaluates WHERE conditions against one row of data
public class Evaluator {
    //Returns true when a row satisfies the condition; a missing condition matches every row
    public boolean matches(Condition condition, Map<String, Object> row) {
        if (condition == null) {
            return true;
        }
        if (row == null) {
            throw new IllegalArgumentException("Cannot evaluate a condition against a null row");
        }
        if (condition.comparisons.isEmpty()
                || condition.operators.size() != condition.comparisons.size() - 1) {
            throw new IllegalArgumentException("Condition has an invalid comparison chain");
        }

        //The grammar stores AND/OR links in order, so evaluate the chain from left to right
        boolean result = matches(condition.comparisons.get(0), row);
        for (int i = 0; i < condition.operators.size(); i++) {
            boolean next = matches(condition.comparisons.get(i + 1), row);
            if (condition.operators.get(i) == Condition.LogicalOperator.AND) {
                result = result && next;
            } else {
                result = result || next;
            }
        }
        return result;
    }

    //Compares the left and right values using the requested relational operator
    public boolean matches(Condition.Comparison comparison, Map<String, Object> row) {
        Object left = findValue(row, comparison.leftAttribute);
        Object right = comparison.rightOperandIsAttribute
                ? findValue(row, String.valueOf(comparison.rightOperand))
                : comparison.rightOperand;
        int order = compare(left, right);

        switch (comparison.operator) {
            case "=": return order == 0;
            case "!=": return order != 0;
            case "<": return order < 0;
            case "<=": return order <= 0;
            case ">": return order > 0;
            case ">=": return order >= 0;
            default: throw new IllegalArgumentException("Unknown comparison operator: " + comparison.operator);
        }
    }

    //Finds a row value without depending on the capitalization used by the query
    public Object findValue(Map<String, Object> row, String attributeName) {
        if (row == null) {
            throw new IllegalArgumentException("Cannot read an attribute from a null row");
        }
        if (row.containsKey(attributeName)) {
            return row.get(attributeName);
        }
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(attributeName)) {
                return entry.getValue();
            }
        }
        throw new IllegalArgumentException("Unknown attribute: " + attributeName);
    }

    //Numbers compare as doubles; text compares without regard to capitalization
    public int compare(Object left, Object right) {
        if (left == null || right == null) {
            throw new IllegalArgumentException("Cannot compare a null value");
        }
        if (left instanceof Number && right instanceof Number) {
            return Double.compare(((Number) left).doubleValue(), ((Number) right).doubleValue());
        }
        if (left instanceof CharSequence && right instanceof CharSequence) {
            return left.toString().compareToIgnoreCase(right.toString());
        }
        throw new IllegalArgumentException("Cannot compare values of different types: "
                + left.getClass().getSimpleName() + " and " + right.getClass().getSimpleName());
    }
}
