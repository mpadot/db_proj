package parser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

//Stores comparisons and the AND/OR links that connect them in a WHERE clause
public final class Condition {
    public enum LogicalOperator { AND, OR }

    //Each comparison has a left attribute, operator, and either a literal or another attribute
    public static final class Comparison {
        public final String leftAttribute;
        public final String operator;
        public final Object rightOperand;
        public final boolean rightOperandIsAttribute;

        public Comparison(String leftAttribute, String operator, Object rightOperand,
                boolean rightOperandIsAttribute) {
            this.leftAttribute = leftAttribute;
            this.operator = operator;
            this.rightOperand = rightOperand;
            this.rightOperandIsAttribute = rightOperandIsAttribute;
        }
    }

    //The operators are kept between comparisons in the order they appeared in the input
    public final List<Comparison> comparisons;
    public final List<LogicalOperator> operators;

    public Condition(List<Comparison> comparisons, List<LogicalOperator> operators) {
        this.comparisons = Collections.unmodifiableList(new ArrayList<>(comparisons));
        this.operators = Collections.unmodifiableList(new ArrayList<>(operators));
    }
}
