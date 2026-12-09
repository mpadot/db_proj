package exec;

import java.io.PrintStream;

//Prints SELECT results with a header and numbered rows
public class Printer {
    //Writes a result through the provided stream so callers can use console or file output
    public void print(SelectExecutor.Result result, PrintStream output) {
        if (result == null || output == null) {
            throw new IllegalArgumentException("A result and output stream are required");
        }
        if (result.rows.isEmpty()) {
            output.println("Nothing found");
            return;
        }

        //Prints the selected attribute or aggregate names as the column headers
        output.print("#");
        for (String column : result.columns) {
            output.print("\t" + column);
        }
        output.println();

        //Numbers each result row starting at one
        for (int rowIndex = 0; rowIndex < result.rows.size(); rowIndex++) {
            output.print(rowIndex + 1);
            for (Object value : result.rows.get(rowIndex)) {
                output.print("\t" + String.valueOf(value));
            }
            output.println();
        }
    }
}
