package exec;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import parser.commands.Select;

//Runs a SELECT using rows supplied by the database layer
public class SelectExecutor {
    //The backend implements this interface to provide a table's rows
    public interface TableProvider {
        List<Map<String, Object>> getRows(String tableName);
    }

    //Stores the column headings and projected rows returned by a SELECT
    public static final class Result {
        public final List<String> columns;
        public final List<List<Object>> rows;

        public Result(List<String> columns, List<List<Object>> rows) {
            this.columns = Collections.unmodifiableList(new ArrayList<>(columns));
            List<List<Object>> copiedRows = new ArrayList<>();
            for (List<Object> row : rows) {
                copiedRows.add(Collections.unmodifiableList(new ArrayList<>(row)));
            }
            this.rows = Collections.unmodifiableList(copiedRows);
        }
    }

    private final Evaluator evaluator;

    public SelectExecutor() {
        this(new Evaluator());
    }

    public SelectExecutor(Evaluator evaluator) {
        if (evaluator == null) {
            throw new IllegalArgumentException("SELECT needs an evaluator");
        }
        this.evaluator = evaluator;
    }

    //Builds joined rows, filters them, and projects the selected columns or aggregates
    public Result execute(Select select, TableProvider tableProvider) {
        if (select == null || tableProvider == null) {
            throw new IllegalArgumentException("SELECT and table provider are required");
        }
        if (select.tableNames.isEmpty() || select.items.isEmpty()) {
            throw new IllegalArgumentException("SELECT needs at least one item and one table");
        }

        List<Map<String, Object>> joinedRows = makeJoinedRows(select.tableNames, tableProvider);
        List<Map<String, Object>> matchingRows = new ArrayList<>();
        for (Map<String, Object> row : joinedRows) {
            if (evaluator.matches(select.condition, row)) {
                matchingRows.add(row);
            }
        }

        if (hasAggregate(select)) {
            return aggregate(select.items, matchingRows);
        }
        return project(select.items, matchingRows);
    }

    //Combines all table rows into candidate rows, then WHERE filters them in execute()
    private List<Map<String, Object>> makeJoinedRows(List<String> tableNames,
            TableProvider tableProvider) {
        List<Map<String, Object>> combined = new ArrayList<>();
        combined.add(new LinkedHashMap<String, Object>());

        for (String tableName : tableNames) {
            List<Map<String, Object>> tableRows = tableProvider.getRows(tableName);
            if (tableRows == null) {
                throw new IllegalArgumentException("No rows returned for table: " + tableName);
            }

            List<Map<String, Object>> next = new ArrayList<>();
            for (Map<String, Object> priorRow : combined) {
                for (Map<String, Object> tableRow : tableRows) {
                    if (tableRow == null) {
                        throw new IllegalArgumentException("Table " + tableName + " contains a null row");
                    }
                    next.add(mergeRows(priorRow, tableName, tableRow));
                }
            }
            combined = next;
        }
        return combined;
    }

    //Copies a row and adds qualified names plus unqualified names for query lookup
    private Map<String, Object> mergeRows(Map<String, Object> prior, String tableName,
            Map<String, Object> tableRow) {
        Map<String, Object> merged = new LinkedHashMap<>(prior);
        for (Map.Entry<String, Object> entry : tableRow.entrySet()) {
            String attributeName = entry.getKey();
            String qualifiedName = tableName + "." + attributeName;
            if (!containsIgnoreCase(merged, qualifiedName)) {
                merged.put(qualifiedName, entry.getValue());
            }
            //For duplicate unqualified names, the first table in FROM order is used
            if (!containsIgnoreCase(merged, attributeName)) {
                merged.put(attributeName, entry.getValue());
            }
        }
        return merged;
    }

    //Checks for a key without depending on its capitalization
    private boolean containsIgnoreCase(Map<String, Object> row, String key) {
        for (String existing : row.keySet()) {
            if (existing.equalsIgnoreCase(key)) {
                return true;
            }
        }
        return false;
    }

    //Projects requested attributes for each matching row
    private Result project(List<Select.SelectItem> items, List<Map<String, Object>> rows) {
        List<String> columns = new ArrayList<>();
        for (Select.SelectItem item : items) {
            columns.add(item.attributeName);
        }

        List<List<Object>> outputRows = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            List<Object> outputRow = new ArrayList<>();
            for (Select.SelectItem item : items) {
                outputRow.add(evaluator.findValue(row, item.attributeName));
            }
            outputRows.add(outputRow);
        }
        return new Result(columns, outputRows);
    }

    //Calculates each aggregate over the same set of matching rows
    private Result aggregate(List<Select.SelectItem> items, List<Map<String, Object>> rows) {
        for (Select.SelectItem item : items) {
            if (!item.isAggregate()) {
                throw new IllegalArgumentException("Aggregate and non-aggregate SELECT items cannot be mixed");
            }
        }

        List<String> columns = new ArrayList<>();
        List<Object> values = new ArrayList<>();
        for (Select.SelectItem item : items) {
            String function = item.functionName.toUpperCase(java.util.Locale.ROOT);
            String argument = item.argument;
            columns.add(function + "(" + argument + ")");
            values.add(calculateAggregate(function, argument, rows));
        }

        List<List<Object>> outputRows = new ArrayList<>();
        outputRows.add(values);
        return new Result(columns, outputRows);
    }

    //Returns the value for COUNT, MIN, MAX, or AVERAGE
    private Object calculateAggregate(String function, String argument,
            List<Map<String, Object>> rows) {
        if ("COUNT".equals(function)) {
            if ("*".equals(argument)) {
                return Integer.valueOf(rows.size());
            }
            int count = 0;
            for (Map<String, Object> row : rows) {
                if (evaluator.findValue(row, argument) != null) {
                    count++;
                }
            }
            return Integer.valueOf(count);
        }

        Object result = null;
        double total = 0.0;
        int numericCount = 0;
        for (Map<String, Object> row : rows) {
            Object value = evaluator.findValue(row, argument);
            if ("AVERAGE".equals(function)) {
                if (!(value instanceof Number)) {
                    throw new IllegalArgumentException("AVERAGE requires a numeric attribute: " + argument);
                }
                total += ((Number) value).doubleValue();
                numericCount++;
            } else if (result == null
                    || ("MIN".equals(function) && evaluator.compare(value, result) < 0)
                    || ("MAX".equals(function) && evaluator.compare(value, result) > 0)) {
                result = value;
            }
        }

        if ("AVERAGE".equals(function)) {
            return numericCount == 0 ? null : Double.valueOf(total / numericCount);
        }
        return result;
    }

    //Checks whether any requested item is an aggregate function
    private boolean hasAggregate(Select select) {
        for (Select.SelectItem item : select.items) {
            if (item.isAggregate()) {
                return true;
            }
        }
        return false;
    }
}
