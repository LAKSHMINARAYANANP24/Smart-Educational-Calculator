// JavaFX imports
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.stage.FileChooser;
import javafx.geometry.Insets;

// Math (matrix)
import org.apache.commons.math3.linear.*;

// Symja
import org.matheclipse.core.eval.ExprEvaluator;
import org.matheclipse.core.interfaces.IExpr;

// Java I/O + Utils
import java.io.*;
import java.text.DecimalFormat;
import java.util.*;
import java.util.stream.Collectors;

public class SmartEducationalCalculator extends Application {

    private final DecimalFormat df = new DecimalFormat("0.######");

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        // Existing Basic Calc Tab
        tabs.getTabs().add(new Tab("Basic Calc", createBasicCalcTab()));
        tabs.getTabs().add(new Tab("Expression", createExpressionTab()));
        tabs.getTabs().add(new Tab("Statistics", createStatisticsTab(stage)));
        tabs.getTabs().add(new Tab("Matrix", createMatrixTab()));
        tabs.getTabs().add(new Tab("Graph", createGraphTab()));
        tabs.getTabs().add(new Tab("Differentiation", createDifferentiationTab()));

        // New Integration Tab
        tabs.getTabs().add(new Tab("Integration", createIntegrationTab()));

        stage.setTitle("MODERN DROGGIS CALC [MDC]");
        stage.setScene(new Scene(tabs, 1000, 700));
        stage.show();
    }

    // ---------------- BASIC CALC TAB ----------------
    private VBox createBasicCalcTab() {
        TextField num1 = new TextField();
        num1.setPromptText("Enter first number");

        TextField num2 = new TextField();
        num2.setPromptText("Enter second number");

        Label result = new Label("Result: ");
        HBox row = new HBox(10);

        Button add = new Button("+");
        Button sub = new Button("-");
        Button mul = new Button("×");
        Button div = new Button("÷");
        Button sqrt = new Button("√");
        Button pow = new Button("^");
        Button pct = new Button("% of");

        add.setOnAction(e -> doBinary(num1, num2, result, (a, b) -> a + b, "a+b"));
        sub.setOnAction(e -> doBinary(num1, num2, result, (a, b) -> a - b, "a-b"));
        mul.setOnAction(e -> doBinary(num1, num2, result, (a, b) -> a * b, "a×b"));
        div.setOnAction(e -> {
            try {
                double a = Double.parseDouble(num1.getText());
                double b = Double.parseDouble(num2.getText());
                if (b == 0) {
                    result.setText("Error: Divide by zero");
                    return;
                }
                result.setText("Result: " + df.format(a / b));
            } catch (Exception ex) {
                result.setText("Error: " + ex.getMessage());
            }
        });
        sqrt.setOnAction(e -> {
            try {
                double a = Double.parseDouble(num1.getText());
                result.setText("√" + a + " = " + df.format(Math.sqrt(a)));
            } catch (Exception ex) {
                result.setText("Error: " + ex.getMessage());
            }
        });
        pow.setOnAction(e -> doBinary(num1, num2, result, Math::pow, "a^b"));
        pct.setOnAction(e -> doBinary(num1, num2, result, (a, b) -> (a / 100.0) * b, "a% of b"));

        row.getChildren().addAll(add, sub, mul, div, sqrt, pow, pct);

        VBox v = new VBox(10, new Label("Basic Calculator"), num1, num2, row, result);
        v.setPadding(new Insets(12));
        return v;
    }

    private interface BinOp {
        double apply(double a, double b);
    }

    private void doBinary(TextField aField, TextField bField, Label out, BinOp op, String label) {
        try {
            double a = Double.parseDouble(aField.getText());
            double b = Double.parseDouble(bField.getText());
            out.setText("Result (" + label + "): " + df.format(op.apply(a, b)));
        } catch (Exception ex) {
            out.setText("Error: " + ex.getMessage());
        }
    }
 
    // ---------------- EXPRESSION TAB (with school-style steps) ----------------
    private VBox createExpressionTab() {
        TextArea input = new TextArea();
        input.setPromptText("Enter statements separated by ';'\nExamples:\n" +
                "x=5; y=3; (x^2 + y)/2\n" +
                "log(8,2) + 3*(4-1)^2\n" +
                "sin(pi/6) + ln(2)^2");

        Button eval = new Button("Evaluate (with steps)");
        TextArea out = new TextArea();
        out.setEditable(false);
        out.setPrefRowCount(20);
        out.setStyle("-fx-font-family: 'Consolas', 'Courier New', monospace;");

        eval.setOnAction(e -> {
            String all = input.getText().trim();
            if (all.isEmpty()) { out.setText("Please enter expression(s)."); return; }

            // Split by ';'
            String[] statements = Arrays.stream(all.split(";"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toArray(String[]::new);

            if (statements.length == 0) { out.setText("No valid expressions found."); return; }

            Map<String, Double> vars = new LinkedHashMap<>();
            StringBuilder sb = new StringBuilder();
            int stepGroup = 1;

            for (int i = 0; i < statements.length; i++) {
                String s = statements[i];
                if (s.contains("=")) {
                    // Assignment
                    int eq = s.indexOf('=');
                    String var = s.substring(0, eq).trim();
                    String rhs = s.substring(eq+1).trim();

                    // Evaluate RHS with current vars
                    try {
                        StepwiseEvaluator.EvalResult er = StepwiseEvaluator.evaluateWithVars(rhs, vars);
                        double val = er.result;
                        vars.put(var, val);

                        sb.append("Assignment ").append(stepGroup++).append(": ").append(var).append(" = ").append(rhs).append("\n");
                        List<String> friendly = TeacherSteps.makeFriendly(er.steps, er.result);
                        for (String line : friendly) sb.append("  ").append(line).append("\n");
                        sb.append("  ⇒ ").append(var).append(" = ").append(df.format(val)).append("\n\n");
                    } catch (Exception ex2) {
                        sb.append("Error in assignment '").append(s).append("': ").append(ex2.getMessage()).append("\n\n");
                        out.setText(sb.toString());
                        return;
                    }
                } else {
                    // The final expression to evaluate
                    try {
                        StepwiseEvaluator.EvalResult er = StepwiseEvaluator.evaluateWithVars(s, vars);
                        sb.append("Final Expression: ").append(s).append("\n");
                        if (!vars.isEmpty()) sb.append("Using variables: ").append(vars).append("\n");
                        List<String> friendly = TeacherSteps.makeFriendly(er.steps, er.result);
                        for (String line : friendly) sb.append("  ").append(line).append("\n");
                        sb.append("\nFinal Answer = ").append(df.format(er.result)).append("\n");
                    } catch (Exception ex2) {
                        sb.append("Error in expression '").append(s).append("': ").append(ex2.getMessage()).append("\n");
                    }
                }
            }

            out.setText(sb.toString());
        });

        VBox v = new VBox(10, new Label("Expression(s):"), input, eval, new Label("Step-by-step:"), out);
        v.setPadding(new Insets(12));
        return v;
    }

    // ---------------- STATISTICS TAB ----------------
    private VBox createStatisticsTab(Stage stage) {
        TextArea input = new TextArea();
        input.setPromptText("Enter numbers separated by space/comma OR load a CSV");

        Button load = new Button("Load CSV");
        Button calc = new Button("Compute Statistics");
        TextArea out = new TextArea();
        out.setEditable(false);

        load.setOnAction(e -> {
            FileChooser ch = new FileChooser();
            ch.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
            File file = ch.showOpenDialog(stage);
            if (file != null) {
                try (BufferedReader br = new BufferedReader(new FileReader(file))) {
                    String line; StringBuilder sb = new StringBuilder();
                    while ((line = br.readLine()) != null) sb.append(line).append(" ");
                    input.setText(sb.toString().replace(",", " "));
                } catch (Exception ex) {
                    out.setText("Error reading CSV: " + ex.getMessage());
                }
            }
        });

        calc.setOnAction(e -> {
            try {
                String txt = input.getText().trim();
                if (txt.isEmpty()) { out.setText("Please enter numbers."); return; }
                String[] tokens = txt.split("[,\\s]+");
                double[] a = Arrays.stream(tokens).mapToDouble(Double::parseDouble).toArray();
                Arrays.sort(a);
                int n = a.length;
                double min = a[0], max = a[n-1];
                double sum = Arrays.stream(a).sum();
                double mean = sum / n;
                double median = (n%2==0)? (a[n/2-1]+a[n/2])/2.0 : a[n/2];
                Map<Double, Long> freq = Arrays.stream(a).boxed()
                        .collect(Collectors.groupingBy(x->x, LinkedHashMap::new, Collectors.counting()));
                long maxF = freq.values().stream().mapToLong(Long::longValue).max().orElse(1);
                List<Double> modes = freq.entrySet().stream().filter(e2->e2.getValue()==maxF).map(Map.Entry::getKey).collect(Collectors.toList());
                double q1 = a[n/4], q3 = a[(3*n)/4];
                double var = Arrays.stream(a).map(x->(x-mean)*(x-mean)).sum()/n;
                double sd = Math.sqrt(var);

                StringBuilder sb = new StringBuilder();
                sb.append("Count: ").append(n).append("\n");
                sb.append("Min: ").append(min).append("\n");
                sb.append("Max: ").append(max).append("\n");
                sb.append("Sum: ").append(df.format(sum)).append("\n");
                sb.append("Mean: ").append(df.format(mean)).append("\n");
                sb.append("Median: ").append(df.format(median)).append("\n");
                sb.append("Mode(s): ").append(modes).append("\n");
                sb.append("Q1 (25th%): ").append(df.format(q1)).append("\n");
                sb.append("Q3 (75th%): ").append(df.format(q3)).append("\n");
                sb.append("Variance: ").append(df.format(var)).append("\n");
                sb.append("Std Dev: ").append(df.format(sd)).append("\n");
                out.setText(sb.toString());
            } catch (Exception ex) {
                out.setText("Invalid input. Only numbers allowed.");
            }
        });

        VBox v = new VBox(10, new Label("Statistics"), input, new HBox(10, load, calc), out);
        v.setPadding(new Insets(12));
        return v;
    }

    private VBox createMatrixTab() {
        TextArea aField = new TextArea();
        aField.setPromptText("Enter Matrix A (rows by ';', elements by space)\nExample:\n1 2; 3 4");
        aField.setPrefRowCount(6);

        TextArea bField = new TextArea();
        bField.setPromptText("Enter Matrix B (for A+B, A-B, A×B)");
        bField.setPrefRowCount(6);

        Button add = new Button("A + B");
        Button sub = new Button("A - B");
        Button mul = new Button("A × B (with steps)");
        Button det = new Button("det(A)");
        Button tr = new Button("transpose(A)");
        Button inv = new Button("inverse(A)");
        Button eig = new Button("Eigen (A)");

        TextArea out = new TextArea();
        out.setEditable(false);
        out.setPrefRowCount(12);

        // Existing button actions
        add.setOnAction(e -> {
            try {
                RealMatrix A = parseMatrix(aField.getText());
                RealMatrix B = parseMatrix(bField.getText());
                out.setText("A + B =\n" + matrixToString(A.add(B)));
            } catch (Exception ex) { out.setText("Error: " + ex.getMessage()); }
        });

        sub.setOnAction(e -> {
            try {
                RealMatrix A = parseMatrix(aField.getText());
                RealMatrix B = parseMatrix(bField.getText());
                out.setText("A - B =\n" + matrixToString(A.subtract(B)));
            } catch (Exception ex) { out.setText("Error: " + ex.getMessage()); }
        });

        mul.setOnAction(e -> {
            try {
                RealMatrix A = parseMatrix(aField.getText());
                RealMatrix B = parseMatrix(bField.getText());
                RealMatrix C = A.multiply(B);
                StringBuilder sb = new StringBuilder();
                sb.append("A × B =\n").append(matrixToString(C)).append("\n");
                sb.append("Multiplication steps (row·column):\n").append(multiplicationSteps(A,B));
                out.setText(sb.toString());
            } catch (Exception ex) { out.setText("Error: " + ex.getMessage()); }
        });

        det.setOnAction(e -> {
            try {
                RealMatrix A = parseMatrix(aField.getText());
                double d = new LUDecomposition(A).getDeterminant();
                out.setText("det(A) = " + df.format(d));
            } catch (Exception ex) { out.setText("Error: " + ex.getMessage()); }
        });

        tr.setOnAction(e -> {
            try {
                RealMatrix A = parseMatrix(aField.getText());
                out.setText("transpose(A) =\n" + matrixToString(A.transpose()));
            } catch (Exception ex) { out.setText("Error: " + ex.getMessage()); }
        });

        inv.setOnAction(e -> {
            try {
                RealMatrix A = parseMatrix(aField.getText());
                RealMatrix invA = new LUDecomposition(A).getSolver().getInverse();
                out.setText("inverse(A) =\n" + matrixToString(invA));
            } catch (Exception ex) { out.setText("Error: " + ex.getMessage()); }
        });

        // New Eigen button action
        eig.setOnAction(e -> {
            try {
                RealMatrix A = parseMatrix(aField.getText());
                EigenDecomposition eigDecomp = new EigenDecomposition(A);
                StringBuilder sb = new StringBuilder();

                sb.append("Eigenvalues:\n");
                double[] vals = eigDecomp.getRealEigenvalues();
                for (double v : vals) sb.append(df.format(v)).append("\n");

                sb.append("\nEigenvectors (columns):\n");
                RealMatrix V = eigDecomp.getV();
                for (int i = 0; i < V.getColumnDimension(); i++) {
                    sb.append(Arrays.toString(V.getColumn(i))).append("\n");
                }

                out.setText(sb.toString());
            } catch (Exception ex) {
                out.setText("Error: " + ex.getMessage());
            }
        });

        HBox ops = new HBox(8, add, sub, mul, det, tr, inv, eig);
        VBox v = new VBox(10, new Label("Matrix A:"), aField, new Label("Matrix B:"), bField, ops, new Label("Result / Steps:"), out);
        v.setPadding(new Insets(12));
        return v;
    }

    // ---------------- GRAPH TAB ----------------
    private VBox createGraphTab() {
        TextField funcsField = new TextField("sin(x)");
        funcsField.setPromptText("Enter functions separated by commas. Use 'x'. e.g. sin(x), log(x,2), x^2");
        TextField xmin = new TextField("-10");
        TextField xmax = new TextField("10");
        TextField step = new TextField("0.05");
        Button plot = new Button("Plot");

        NumberAxis xAxis = new NumberAxis();
        NumberAxis yAxis = new NumberAxis();
        xAxis.setLabel("x");
        yAxis.setLabel("f(x)");
        LineChart<Number, Number> chart = new LineChart<>(xAxis, yAxis);
        chart.setCreateSymbols(false);
        chart.setLegendVisible(true);

        plot.setOnAction(e -> {
            chart.getData().clear();
            String[] funcs = funcsField.getText().split(",");
            double x0, x1, h;
            try {
                x0 = Double.parseDouble(xmin.getText().trim());
                x1 = Double.parseDouble(xmax.getText().trim());
                h = Double.parseDouble(step.getText().trim());
                if (h <= 0) throw new IllegalArgumentException("Step must be > 0");
            } catch (Exception ex) {
                new Alert(Alert.AlertType.ERROR, "Invalid range/step: " + ex.getMessage()).showAndWait();
                return;
            }

            for (String raw : funcs) {
                String f = raw.trim();
                if (f.isEmpty()) continue;
                XYChart.Series<Number, Number> series = new XYChart.Series<>();
                series.setName(f);
                for (double x = x0; x <= x1; x += h) {
                    try {
                        StepwiseEvaluator.EvalResult er = StepwiseEvaluator.evaluateWithX(f, x);
                        double y = er.result;
                        if (Double.isFinite(y)) series.getData().add(new XYChart.Data<>(x, y));
                    } catch (Exception ex2) {
                        // domain errors ignored
                    }
                }
                chart.getData().add(series);
            }
        });

        HBox controls = new HBox(8,
                new Label("f(x):"), funcsField,
                new Label("x min:"), xmin,
                new Label("x max:"), xmax,
                new Label("step:"), step,
                plot
        );
        controls.setPadding(new Insets(10));

        VBox layout = new VBox(8, controls, chart);
        layout.setPadding(new Insets(10));
        return layout;
    }

    // ---------------- MATRIX HELPERS ----------------
    private RealMatrix parseMatrix(String text) throws Exception {
        text = text.trim();
        if (text.isEmpty()) throw new IllegalArgumentException("Matrix input is empty");
        String[] rows = text.split(";");
        double[][] data = new double[rows.length][];
        int colCount = -1;
        for (int i = 0; i < rows.length; i++) {
            String[] vals = rows[i].trim().split("\\s+");
            if (colCount == -1) colCount = vals.length;
            else if (vals.length != colCount) throw new IllegalArgumentException("All rows must have same number of columns");
            data[i] = new double[colCount];
            for (int j = 0; j < colCount; j++) {
                data[i][j] = Double.parseDouble(vals[j]);
            }
        }
        return MatrixUtils.createRealMatrix(data);
    }

    private String matrixToString(RealMatrix m) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < m.getRowDimension(); i++) {
            for (int j = 0; j < m.getColumnDimension(); j++) {
                sb.append(df.format(m.getEntry(i,j))).append("\t");
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    private String multiplicationSteps(RealMatrix A, RealMatrix B) {
        if (A.getColumnDimension() != B.getRowDimension()) return "Cannot multiply: incompatible dimensions";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < A.getRowDimension(); i++) {
            for (int j = 0; j < B.getColumnDimension(); j++) {
                double sum = 0;
                sb.append("C[").append(i+1).append(",").append(j+1).append("] = ");
                for (int k = 0; k < A.getColumnDimension(); k++) {
                double prod = A.getEntry(i,k) * B.getEntry(k,j);
                sum += prod;
                sb.append("(").append(df.format(A.getEntry(i,k))).append("×").append(df.format(B.getEntry(k,j))).append(")");
                if (k < A.getColumnDimension()-1) sb.append(" + ");
            }
            sb.append(" = ").append(df.format(sum)).append("\n");
        }
    }
    return sb.toString();
}



    // ===================== Stepwise Evaluator (with variables) =====================
    static class StepwiseEvaluator {
        static class EvalResult { final double result; final List<String> steps; EvalResult(double r, List<String> s) { result = r; steps = s; } }

        static EvalResult evaluate(String expr) { return evaluateWithVars(expr, Collections.emptyMap()); }

        static EvalResult evaluateWithVars(String expr, Map<String, Double> vars) {
            List<String> steps = new ArrayList<>();
            String transformed = transformTwoArgLog(expr, steps);    // log(a,b) -> ln(a)/ln(b)
            String normalized = normalize(transformed, vars);        // substitute pi, e, and all variables
            steps.add("Normalize: " + normalized);
            List<Token> tokens = tokenize(normalized);
            steps.add("Tokens: " + tokens.stream().map(t -> t.value).collect(Collectors.joining(" ")));
            List<Token> rpn = toRPN(tokens);
            steps.add("Postfix (RPN): " + rpn.stream().map(t -> t.value).collect(Collectors.joining(" ")));
            double val = evalRPN(rpn, steps);
            steps.add("Final = " + val);
            return new EvalResult(val, steps);
        }

        static EvalResult evaluateWithX(String expr, double xValue) {
            Map<String, Double> vars = new HashMap<>();
            vars.put("x", xValue);
            return evaluateWithVars(expr, vars);
        }

        static String normalize(String expr, Map<String, Double> vars) {
            String s = expr.trim()
                    .replaceAll("(?i)\\bpi\\b", Double.toString(Math.PI))
                    .replaceAll("(?i)\\be\\b", Double.toString(Math.E));
            // Replace each variable by numeric value (whole word match)
            for (Map.Entry<String, Double> en : vars.entrySet()) {
                String name = en.getKey();
                String val = en.getValue().toString();
                s = s.replaceAll("\\b" + java.util.regex.Pattern.quote(name) + "\\b", val);
            }
            return s;
        }

        // transform log(a,b) into (ln(a)/ln(b)) and record step
        static String transformTwoArgLog(String input, List<String> steps) {
            String s = input;
            StringBuilder out = new StringBuilder();
            int i = 0, n = s.length();
            boolean changed = false;
            while (i < n) {
                if (i + 4 <= n && s.regionMatches(true, i, "log(", 0, 4)) {
                    int startArgs = i + 4; int depth = 1; int j = startArgs; int commaAt = -1;
                    while (j < n && depth > 0) {
                        char c = s.charAt(j);
                        if (c == '(') depth++;
                        else if (c == ')') depth--;
                        else if (c == ',' && depth == 1) commaAt = j;
                        j++;
                    }
                    if (depth == 0 && commaAt != -1) {
                        String a = s.substring(startArgs, commaAt);
                        String b = s.substring(commaAt + 1, j - 1);
                        String repl = "(ln(" + a + ")/ln(" + b + "))";
                        out.append(repl);
                        i = j;
                        changed = true;
                        continue;
                    }
                }
                out.append(s.charAt(i));
                i++;
            }
            String result = out.toString();
            if (changed) steps.add("Transform: log(a,b) -> ln(a)/ln(b)  =>  " + result);
            return result;
        }

        enum Type { NUMBER, OP, FUNC, LPAREN, RPAREN }
        static class Token { final Type type; final String value; Token(Type t, String v) { type = t; value = v; } }

        static List<Token> tokenize(String s) {
            List<Token> out = new ArrayList<>();
            int i = 0, n = s.length();
            while (i < n) {
                char c = s.charAt(i);
                if (Character.isWhitespace(c)) { i++; continue; }
                if (Character.isDigit(c) || c == '.') {
                    int j = i + 1;
                    while (j < n && (Character.isDigit(s.charAt(j)) || s.charAt(j) == '.')) j++;
                    // scientific notation e/E
                    if (j < n && (s.charAt(j) == 'e' || s.charAt(j) == 'E')) {
                        int k = j + 1; if (k < n && (s.charAt(k) == '+' || s.charAt(k) == '-')) k++;
                        while (k < n && Character.isDigit(s.charAt(k))) k++;
                        j = k;
                    }
                    out.add(new Token(Type.NUMBER, s.substring(i, j)));
                    i = j; continue;
                }
                if (Character.isLetter(c)) {
                    int j = i + 1;
                    while (j < n && (Character.isLetter(s.charAt(j)) || Character.isDigit(s.charAt(j)))) j++;
                    String name = s.substring(i, j).toLowerCase();
                    out.add(new Token(Type.FUNC, name));  // functions only (variables already substituted)
                    i = j; continue;
                }
                if (c == '(') { out.add(new Token(Type.LPAREN, "(")); i++; continue; }
                if (c == ')') { out.add(new Token(Type.RPAREN, ")")); i++; continue; }
                if ("+-*/^,".indexOf(c) >= 0) { out.add(new Token(Type.OP, Character.toString(c))); i++; continue; }
                throw new IllegalArgumentException("Unexpected char: " + c);
            }

            // handle unary minus: insert 0 before leading '-' or after '(' or another operator
            List<Token> fixed = new ArrayList<>();
            for (int k = 0; k < out.size(); k++) {
                Token t = out.get(k);
                if (t.type == Type.OP && t.value.equals("-") &&
                        (k == 0 || out.get(k-1).type == Type.LPAREN || out.get(k-1).type == Type.OP)) {
                    fixed.add(new Token(Type.NUMBER, "0"));
                }
                fixed.add(t);
            }
            return fixed;
        }

        static int prec(String op) {
            switch (op) {
                case "+": case "-": return 1;
                case "*": case "/": return 2;
                case "^": return 3;
                default: return 0;
            }
        }
        static boolean rightAssoc(String op) { return "^".equals(op); }

        static List<Token> toRPN(List<Token> tokens) {
            List<Token> out = new ArrayList<>();
            Deque<Token> stack = new ArrayDeque<>();
            for (Token t : tokens) {
                switch (t.type) {
                    case NUMBER: out.add(t); break;
                    case FUNC: stack.push(t); break;
                    case OP:
                        if (t.value.equals(",")) {
                            while (!stack.isEmpty() && stack.peek().type != Type.LPAREN) out.add(stack.pop());
                            break;
                        }
                        while (!stack.isEmpty() &&
                                ((stack.peek().type == Type.OP && (prec(stack.peek().value) > prec(t.value) ||
                                        (prec(stack.peek().value) == prec(t.value) && !rightAssoc(t.value))))
                                        || stack.peek().type == Type.FUNC)) {
                            out.add(stack.pop());
                        }
                        stack.push(t);
                        break;
                    case LPAREN: stack.push(t); break;
                    case RPAREN:
                        while (!stack.isEmpty() && stack.peek().type != Type.LPAREN) out.add(stack.pop());
                        if (stack.isEmpty()) throw new IllegalArgumentException("Mismatched parentheses");
                        stack.pop(); // '('
                        if (!stack.isEmpty() && stack.peek().type == Type.FUNC) out.add(stack.pop());
                        break;
                }
            }
            while (!stack.isEmpty()) {
                if (stack.peek().type == Type.LPAREN || stack.peek().type == Type.RPAREN)
                    throw new IllegalArgumentException("Mismatched parentheses");
                out.add(stack.pop());
            }
            return out;
        }

        static double evalRPN(List<Token> rpn, List<String> steps) {
            Deque<Double> st = new ArrayDeque<>();
            for (Token t : rpn) {
                if (t.type == Type.NUMBER) {
                    double v = Double.parseDouble(t.value);
                    st.push(v);
                    steps.add("Push " + v);
                } else if (t.type == Type.OP) {
                    double b = st.pop();
                    double a = st.pop();
                    double r;
                    switch (t.value) {
                        case "+": r = a + b; break;
                        case "-": r = a - b; break;
                        case "*": r = a * b; break;
                        case "/": r = a / b; break;
                        case "^": r = Math.pow(a, b); break;
                        default: throw new IllegalStateException("Unknown operator " + t.value);
                    }
                    steps.add("Apply " + t.value + ": " + a + " " + t.value + " " + b + " = " + r);
                    st.push(r);
                } else if (t.type == Type.FUNC) {
                    String fn = t.value;
                    if (fn.equals("ln")) {
                        double a = st.pop(); double r = Math.log(a); steps.add("ln(" + a + ") = " + r); st.push(r);
                    } else if (fn.equals("log") || fn.equals("log10")) {
                        double a = st.pop(); double r = Math.log10(a); steps.add("log10(" + a + ") = " + r); st.push(r);
                    } else if (fn.equals("sin")) {
                        double a = st.pop(); double r = Math.sin(a); steps.add("sin(" + a + ") = " + r); st.push(r);
                    } else if (fn.equals("cos")) {
                        double a = st.pop(); double r = Math.cos(a); steps.add("cos(" + a + ") = " + r); st.push(r);
                    } else if (fn.equals("tan")) {
                        double a = st.pop(); double r = Math.tan(a); steps.add("tan(" + a + ") = " + r); st.push(r);
                    } else if (fn.equals("sqrt")) {
                        double a = st.pop(); double r = Math.sqrt(a); steps.add("sqrt(" + a + ") = " + r); st.push(r);
                    } else if (fn.equals("abs")) {
                        double a = st.pop(); double r = Math.abs(a); steps.add("abs(" + a + ") = " + r); st.push(r);
                    } else {
                        throw new IllegalArgumentException("Unknown function: " + fn);
                    }
                }
            }
            if (st.size() != 1) throw new IllegalStateException("Invalid expression");
            return st.pop();
        }
    }

    // ---------------- Teacher-friendly steps ----------------
    static class TeacherSteps {
        static List<String> makeFriendly(List<String> technical, double finalResult) {
            List<String> out = new ArrayList<>();
            // Change-of-base notice
            for (String line : technical) {
                if (line.startsWith("Transform:")) {
                    out.add("Apply logarithm rule: log_a(b) = ln(b) / ln(a)");
                    String after = line.contains("=>") ? line.substring(line.indexOf("=>") + 2).trim() : line;
                    out.add("After transformation: " + after);
                    break;
                }
            }
            // Normalization
            for (String line : technical) {
                if (line.startsWith("Normalize:")) {
                    out.add("Substitute constants/variables: " + line.substring("Normalize:".length()).trim());
                    break;
                }
            }
            // Elementary steps
            int step = 1;
            for (String line : technical) {
                if (line.startsWith("Push") || line.startsWith("Tokens") || line.startsWith("Postfix")) continue;
                if (line.startsWith("ln(") || line.startsWith("log10(") || line.startsWith("sin(") || line.startsWith("cos(") ||
                    line.startsWith("tan(") || line.startsWith("sqrt(") || line.startsWith("abs(")) {
                    out.add("Step " + (step++) + ": " + line);
                } else if (line.startsWith("Apply ")) {
                    String friendly = line.replace("Apply ", "Compute ");
                    out.add("Step " + (step++) + ": " + friendly);
                }
            }
            out.add("Therefore, final value = " + finalResult);
            return out;
        }
    }

    // ---------------- DIFFERENTIATION TAB (UPDATED) ----------------
    private VBox createDifferentiationTab() {
        TextField exprField = new TextField("(sin(x))^2");
        exprField.setPromptText("Enter expression, e.g. (sin(x))^2, x^2 + 3*sin(x), ln(x)/x");

        TextField varField = new TextField("x");
        varField.setPrefWidth(60);

        CheckBox simplifyBox = new CheckBox("Simplify & use identities (e.g., 2 sin x cos x → sin(2x))");
        simplifyBox.setSelected(true);

        Button diffBtn = new Button("Differentiate");

        TextArea stepsArea = new TextArea();
        stepsArea.setEditable(false);
        stepsArea.setPrefRowCount(24);
        stepsArea.setStyle("-fx-font-family: 'Consolas', monospace;");

        diffBtn.setOnAction(e -> {
            try {
                String expr = exprField.getText().trim();
                String var = varField.getText().trim();
                if (expr.isEmpty() || var.isEmpty()) {
                    stepsArea.setText("Please enter expression and variable.");
                    return;
                }

                // Parse
                Sym parsed = Parser.parse(expr);

                // Differentiate with detailed steps
                List<String> dSteps = new ArrayList<>();
                Sym derivative = Differentiator.diff(parsed, var, dSteps);

                // Optional simplification (with steps)
                String humanReadableRaw = Pretty.print(derivative);
                StringBuilder sb = new StringBuilder();
                sb.append("Expression: ").append(expr).append("\n");
                sb.append("Differentiate w.r.t ").append(var).append("\n\n");

                sb.append("— Derivative steps —\n");
                for (String sLine : dSteps) sb.append("• ").append(sLine).append("\n");

                sb.append("\nRaw derivative (unsimplified): ").append(humanReadableRaw).append("\n");

                if (simplifyBox.isSelected()) {
                    List<String> simpSteps = new ArrayList<>();
                    Sym simplified = Simplifier.simplify(derivative, simpSteps);

                    // One extra pretty pass after simplification
                    String humanReadableSimp = Pretty.print(simplified);

                    sb.append("\n— Algebraic simplification —\n");
                    if (simpSteps.isEmpty()) {
                        sb.append("• No simplification applicable.\n");
                    } else {
                        for (String sLine : simpSteps) sb.append("• ").append(sLine).append("\n");
                    }

                    sb.append("\nFinal Answer (simplified & human-readable): ")
                      .append(humanReadableSimp).append("\n");
                } else {
                    sb.append("\nFinal Answer (human-readable): ")
                      .append(humanReadableRaw).append("\n");
                }

                stepsArea.setText(sb.toString());
            } catch (Exception ex) {
                stepsArea.setText("Error: " + ex.getMessage());
            }
        });

        HBox inputRow = new HBox(10, new Label("f(x) ="), exprField, new Label("Variable:"), varField, diffBtn);
        VBox v = new VBox(10, inputRow, simplifyBox, new Label("Steps:"), stepsArea);
        v.setPadding(new Insets(12));
        return v;
    }

    // ===================== SYMBOLIC ALGEBRA CLASSES =====================
    interface Sym {}

    static class Var implements Sym {
        final String name;
        Var(String n) { name = n; }
        public String toString() { return name; }
    }

    static class Const implements Sym {
        final double value;
        Const(double v) { value = v; }
        public String toString() {
            if (Double.isNaN(value) || Double.isInfinite(value)) return Double.toString(value);
            return (Math.rint(value) == value) ? Long.toString((long) value) : Double.toString(value);
        }
    }

    static class Add implements Sym {
        final Sym left, right;
        Add(Sym l, Sym r) { left = l; right = r; }
        public String toString() { return "(" + left + " + " + right + ")"; }
    }

    static class Mul implements Sym {
        final Sym left, right;
        Mul(Sym l, Sym r) { left = l; right = r; }
        public String toString() { return "(" + left + "*" + right + ")"; }
    }

    static class Div implements Sym {
        final Sym num, den;
        Div(Sym n, Sym d) { num = n; den = d; }
        public String toString() { return "(" + num + "/" + den + ")"; }
    }

    static class Pow implements Sym {
        final Sym base, exp;
        Pow(Sym b, Sym e) { base = b; exp = e; }
        public String toString() { return "(" + base + "^" + exp + ")"; }
    }

    static class Func implements Sym {
        final String name;
        final Sym arg;
        Func(String n, Sym a) { name = n; arg = a; }
        public String toString() { return name + "(" + arg + ")"; }
    }

    // ===================== DIFFERENTIATOR (unchanged rules, improved messages) =====================
    static class Differentiator {
        public static Sym diff(Sym f, String var, List<String> steps) {
            if (f instanceof Var) {
                Var v = (Var) f;
                if (v.name.equals(var)) {
                    steps.add("d/d" + var + "(" + v.name + ") = 1 (variable rule)");
                    return new Const(1);
                } else {
                    steps.add("d/d" + var + "(" + v.name + ") = 0 (treat as constant)");
                    return new Const(0);
                }
            } else if (f instanceof Const) {
                steps.add("d/d" + var + "(" + ((Const) f).value + ") = 0 (constant rule)");
                return new Const(0);
            } else if (f instanceof Add) {
                Add a = (Add) f;
                steps.add("Sum rule: d/d" + var + "(f + g) = f' + g'");
                return new Add(diff(a.left, var, steps), diff(a.right, var, steps));
            } else if (f instanceof Mul) {
                Mul m = (Mul) f;
                steps.add("Product rule: d/d" + var + "(f·g) = f'·g + f·g'");
                return new Add(new Mul(diff(m.left, var, steps), m.right),
                               new Mul(m.left, diff(m.right, var, steps)));
            } else if (f instanceof Div) {
                Div d = (Div) f;
                steps.add("Quotient rule: d/d" + var + "(f/g) = (f'·g - f·g') / g^2");
                return new Div(
                    new Add(new Mul(diff(d.num, var, steps), d.den),
                            new Mul(new Const(-1), new Mul(d.num, diff(d.den, var, steps)))),
                    new Pow(d.den, new Const(2))
                );
            } else if (f instanceof Pow) {
                Pow p = (Pow) f;
                if (p.exp instanceof Const) {
                    Const c = (Const) p.exp;
                    steps.add("Power rule: d/d" + var + "(f^n) = n·f^(n-1)·f'");
                    return new Mul(new Mul(new Const(c.value), new Pow(p.base, new Const(c.value - 1))),
                                   diff(p.base, var, steps));
                } else {
                    steps.add("General power rule: d/d" + var + "(f^g) = f^g·(g'·ln(f) + g·f'/f)");
                    return new Mul(p, new Add(
                            new Mul(diff(p.exp, var, steps), new Func("ln", p.base)),
                            new Mul(p.exp, new Div(diff(p.base, var, steps), p.base))
                    ));
                }
            } else if (f instanceof Func) {
                Func func = (Func) f;
                Sym arg = func.arg;
                Sym dArg = diff(arg, var, steps);

                switch (func.name) {
                    case "sin": steps.add("Chain rule: d/d" + var + "(sin u) = cos(u)·u'"); return new Mul(new Func("cos", arg), dArg);
                    case "cos": steps.add("Chain rule: d/d" + var + "(cos u) = -sin(u)·u'"); return new Mul(new Const(-1), new Mul(new Func("sin", arg), dArg));
                    case "tan": steps.add("Chain rule: d/d" + var + "(tan u) = sec^2(u)·u'"); return new Mul(new Pow(new Func("sec", arg), new Const(2)), dArg);
                    case "cot": steps.add("Chain rule: d/d" + var + "(cot u) = -csc^2(u)·u'"); return new Mul(new Const(-1), new Mul(new Pow(new Func("csc", arg), new Const(2)), dArg));
                    case "sec": steps.add("Chain rule: d/d" + var + "(sec u) = sec(u)·tan(u)·u'"); return new Mul(new Mul(new Func("sec", arg), new Func("tan", arg)), dArg);
                    case "csc": steps.add("Chain rule: d/d" + var + "(csc u) = -csc(u)·cot(u)·u'"); return new Mul(new Const(-1), new Mul(new Mul(new Func("csc", arg), new Func("cot", arg)), dArg));
                    case "exp": steps.add("Chain rule: d/d" + var + "(exp u) = exp(u)·u'"); return new Mul(new Func("exp", arg), dArg);
                    case "ln":  steps.add("Chain rule: d/d" + var + "(ln u) = (1/u)·u'"); return new Mul(new Div(new Const(1), arg), dArg);
                    case "sqrt":steps.add("Chain rule: d/d" + var + "(sqrt u) = (1/(2·sqrt(u)))·u'"); return new Mul(new Div(new Const(1), new Mul(new Const(2), new Func("sqrt", arg))), dArg);
                    default:
                        steps.add("No built-in rule for " + func.name + "(u); treating as 0 for now.");
                        return new Const(0);
                }
            }
            steps.add("Unknown expression; derivative set to 0");
            return new Const(0);
        }
    }

    // ===================== SIMPLE PARSER (fixed outer parentheses) =====================
    static class Parser {
        static Sym parse(String expr) {
            String s = expr.replaceAll("\\s+", "");
            return parseExpr(s);
        }

        private static Sym parseExpr(String s) {
            s = stripOuterParens(s);

            if (s.matches("[-+]?\\d+(\\.\\d+)?")) return new Const(Double.parseDouble(s));
            if (s.matches("[a-zA-Z]+")) return new Var(s);

            // Binary operators at top level: +, -, *, /, ^
            int p = findTopLevel(s, '+');
            if (p != -1) return new Add(parseExpr(s.substring(0, p)), parseExpr(s.substring(p + 1)));

            // subtraction as addition with -1*
            p = findTopLevelSub(s);
            if (p != -1) return new Add(parseExpr(s.substring(0, p)), new Mul(new Const(-1), parseExpr(s.substring(p + 1))));

            p = findTopLevel(s, '*');
            if (p != -1) return new Mul(parseExpr(s.substring(0, p)), parseExpr(s.substring(p + 1)));

            p = findTopLevel(s, '/');
            if (p != -1) return new Div(parseExpr(s.substring(0, p)), parseExpr(s.substring(p + 1)));

            p = findTopLevel(s, '^');
            if (p != -1) return new Pow(parseExpr(s.substring(0, p)), parseExpr(s.substring(p + 1)));

            // function call: name(arg)
            int idx = s.indexOf('(');
            if (idx > 0 && s.endsWith(")")) {
                String fn = s.substring(0, idx);
                String inside = s.substring(idx + 1, s.length() - 1);
                return new Func(fn, parseExpr(inside));
            }

            throw new IllegalArgumentException("Cannot parse: " + s);
        }

        private static String stripOuterParens(String s) {
            while (s.length() >= 2 && s.charAt(0) == '(' && s.charAt(s.length() - 1) == ')') {
                int depth = 0;
                boolean wraps = true;
                for (int i = 0; i < s.length(); i++) {
                    char c = s.charAt(i);
                    if (c == '(') depth++;
                    else if (c == ')') depth--;
                    if (depth == 0 && i < s.length() - 1) { wraps = false; break; }
                }
                if (wraps) s = s.substring(1, s.length() - 1);
                else break;
            }
            return s;
        }

        private static int findTopLevel(String s, char op) {
            int depth = 0;
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c == '(') depth++;
                else if (c == ')') depth--;
                else if (c == op && depth == 0) return i;
            }
            return -1;
        }

        // Find a true top-level subtraction sign (binary minus), skipping a leading unary minus
        private static int findTopLevelSub(String s) {
            int depth = 0;
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c == '(') depth++;
                else if (c == ')') depth--;
                else if (c == '-' && depth == 0 && i > 0) return i;
            }
            return -1;
        }
    }

    // ===================== PRETTY PRINTER (human readable) =====================
    static class Pretty {
        // precedence: Add=1, Mul/Div=2, Pow=3, Func/Atom=4
        private static int prec(Sym s) {
            if (s instanceof Add) return 1;
            if (s instanceof Mul || s instanceof Div) return 2;
            if (s instanceof Pow) return 3;
            return 4;
        }

        private static String wrap(Sym child, int parentPrec) {
            int pc = prec(child);
            String str = print(child);
            if (pc < parentPrec) return "(" + str + ")";
            return str;
        }

        static String print(Sym s) {
            if (s instanceof Const) {
                // Tidy up integer-like doubles
                double v = ((Const) s).value;
                if (Double.isNaN(v) || Double.isInfinite(v)) return Double.toString(v);
                return (Math.rint(v) == v) ? Long.toString((long) v) : dfFormat(v);
            }
            if (s instanceof Var) return ((Var) s).name;

            if (s instanceof Add) {
                Add a = (Add) s;
                return wrap(a.left, 1) + " + " + wrap(a.right, 1);
            }
            if (s instanceof Mul) {
                Mul m = (Mul) s;
                return wrap(m.left, 2) + " * " + wrap(m.right, 2);
            }
            if (s instanceof Div) {
                Div d = (Div) s;
                return wrap(d.num, 2) + " / " + wrap(d.den, 2);
            }
            if (s instanceof Pow) {
                Pow p = (Pow) s;
                return wrap(p.base, 3) + "^" + wrap(p.exp, 3);
            }
            if (s instanceof Func) {
                Func f = (Func) s;
                return f.name + "(" + print(f.arg) + ")";
            }
            return s.toString();
        }

        private static String dfFormat(double v) {
            DecimalFormat local = new DecimalFormat("0.############");
            return local.format(v);
        }
    }

    // ===================== SIMPLIFIER (with identity 2 sin(x) cos(x) -> sin(2x)) =====================
    static class Simplifier {

        static Sym simplify(Sym s, List<String> steps) {
            Sym prev;
            Sym cur = s;
            do {
                prev = cur;
                cur = basic(cur, steps);
                cur = foldConstants(cur, steps);
                cur = doubleAngleSin(cur, steps); // apply identity last for clarity
            } while (!equalsSym(prev, cur));
            return cur;
        }

        private static Sym basic(Sym s, List<String> steps) {
            if (s instanceof Add) {
                Add a = (Add) s;
                Sym L = basic(a.left, steps);
                Sym R = basic(a.right, steps);
                // 0 + x -> x ; x + 0 -> x
                if (isZero(L)) { steps.add("Simplify: 0 + u → u"); return R; }
                if (isZero(R)) { steps.add("Simplify: u + 0 → u"); return L; }
                return new Add(L, R);
            } else if (s instanceof Mul) {
                Mul m = (Mul) s;
                Sym L = basic(m.left, steps);
                Sym R = basic(m.right, steps);
                // 0 * u -> 0 ; 1 * u -> u ; u * 1 -> u
                if (isZero(L) || isZero(R)) { steps.add("Simplify: u * 0 → 0"); return new Const(0); }
                if (isOne(L)) { steps.add("Simplify: 1 * u → u"); return R; }
                if (isOne(R)) { steps.add("Simplify: u * 1 → u"); return L; }
                return new Mul(L, R);
            } else if (s instanceof Div) {
                Div d = (Div) s;
                Sym N = basic(d.num, steps);
                Sym D = basic(d.den, steps);
                if (isZero(N)) { steps.add("Simplify: 0 / u → 0"); return new Const(0); }
                if (isOne(D)) { steps.add("Simplify: u / 1 → u"); return N; }
                return new Div(N, D);
            } else if (s instanceof Pow) {
                Pow p = (Pow) s;
                Sym B = basic(p.base, steps);
                Sym E = basic(p.exp, steps);
                if (isZero(E)) { steps.add("Simplify: u^0 → 1"); return new Const(1); }
                if (isOne(E))  { steps.add("Simplify: u^1 → u"); return B; }
                if (isZero(B)) { steps.add("Simplify: 0^u → 0 (u>0)"); return new Const(0); }
                if (isOne(B))  { steps.add("Simplify: 1^u → 1"); return new Const(1); }
                return new Pow(B, E);
            } else if (s instanceof Func) {
                Func f = (Func) s;
                Sym A = basic(f.arg, steps);
                return new Func(f.name, A);
            }
            return s;
        }

        private static Sym foldConstants(Sym s, List<String> steps) {
            if (s instanceof Add) {
                Add a = (Add) s;
                Sym L = foldConstants(a.left, steps);
                Sym R = foldConstants(a.right, steps);
                if (L instanceof Const && R instanceof Const) {
                    double v = ((Const) L).value + ((Const) R).value;
                    steps.add("Fold: constant add → " + v);
                    return new Const(v);
                }
                return new Add(L, R);
            } else if (s instanceof Mul) {
                // flatten to collect constants
                List<Sym> factors = new ArrayList<>();
                collectMul(s, factors);
                double constProd = 1.0;
                List<Sym> nonConst = new ArrayList<>();
                for (Sym f : factors) {
                    if (f instanceof Const) constProd *= ((Const) f).value;
                    else nonConst.add(f);
                }
                if (nonConst.isEmpty()) {
                    steps.add("Fold: all constants in product → " + constProd);
                    return new Const(constProd);
                }
                Sym acc = new Const(constProd);
                for (Sym f : nonConst) acc = new Mul(acc, foldConstants(f, steps));
                return acc;
            } else if (s instanceof Div) {
                Div d = (Div) s;
                Sym N = foldConstants(d.num, steps);
                Sym D = foldConstants(d.den, steps);
                if (N instanceof Const && D instanceof Const) {
                    double v = ((Const) N).value / ((Const) D).value;
                    steps.add("Fold: constant division → " + v);
                    return new Const(v);
                }
                return new Div(N, D);
            } else if (s instanceof Pow) {
                Pow p = (Pow) s;
                Sym B = foldConstants(p.base, steps);
                Sym E = foldConstants(p.exp, steps);
                if (B instanceof Const && E instanceof Const) {
                    double v = Math.pow(((Const) B).value, ((Const) E).value);
                    steps.add("Fold: constant power → " + v);
                    return new Const(v);
                }
                return new Pow(B, E);
            } else if (s instanceof Func) {
                Func f = (Func) s;
                Sym A = foldConstants(f.arg, steps);
                return new Func(f.name, A);
            }
            return s;
        }

        // Apply sin double-angle: 2*sin(u)*cos(u) → sin(2*u)
        private static Sym doubleAngleSin(Sym s, List<String> steps) {
            if (s instanceof Mul) {
                List<Sym> factors = new ArrayList<>();
                collectMul(s, factors);

                // Find 2, sin(u), cos(u)
                int idxConst = -1, idxSin = -1, idxCos = -1;
                Sym uSin = null, uCos = null;

                for (int i = 0; i < factors.size(); i++) {
                    Sym f = factors.get(i);
                    if (idxConst == -1 && f instanceof Const && Math.abs(((Const) f).value - 2.0) == 0.0) {
                        idxConst = i; continue;
                    }
                    if (idxSin == -1 && f instanceof Func && ((Func) f).name.equals("sin")) {
                        idxSin = i; uSin = ((Func) f).arg; continue;
                    }
                    if (idxCos == -1 && f instanceof Func && ((Func) f).name.equals("cos")) {
                        idxCos = i; uCos = ((Func) f).arg; continue;
                    }
                }
                if (idxConst != -1 && idxSin != -1 && idxCos != -1 && equalsSym(uSin, uCos)) {
                    // Build sin(2*u)
                    Sym u = uSin;
                    Sym replaced = new Func("sin", new Mul(new Const(2), u));
                    List<Sym> remaining = new ArrayList<>();
                    for (int i = 0; i < factors.size(); i++) {
                        if (i != idxConst && i != idxSin && i != idxCos) remaining.add(factors.get(i));
                    }
                    Sym acc = replaced;
                    for (Sym f : remaining) acc = new Mul(acc, doubleAngleSin(f, steps));
                    steps.add("Identity: 2·sin(u)·cos(u) → sin(2u)");
                    return acc;
                }
                // Recurse on children when not matched
                Sym acc = new Const(1);
                for (Sym f : factors) acc = new Mul(acc, doubleAngleSin(f, steps));
                return acc;
            } else if (s instanceof Add) {
                Add a = (Add) s;
                return new Add(doubleAngleSin(a.left, steps), doubleAngleSin(a.right, steps));
            } else if (s instanceof Div) {
                Div d = (Div) s;
                return new Div(doubleAngleSin(d.num, steps), doubleAngleSin(d.den, steps));
            } else if (s instanceof Pow) {
                Pow p = (Pow) s;
                return new Pow(doubleAngleSin(p.base, steps), doubleAngleSin(p.exp, steps));
            } else if (s instanceof Func) {
                Func f = (Func) s;
                return new Func(f.name, doubleAngleSin(f.arg, steps));
            }
            return s;
        }

        // Helpers
        private static boolean isZero(Sym s) { return s instanceof Const && ((Const) s).value == 0.0; }
        private static boolean isOne(Sym s)  { return s instanceof Const && ((Const) s).value == 1.0; }

        private static void collectMul(Sym s, List<Sym> out) {
            if (s instanceof Mul) {
                Mul m = (Mul) s;
                collectMul(m.left, out);
                collectMul(m.right, out);
            } else {
                out.add(s);
            }
        }

        // Structural equality for simple trees
        private static boolean equalsSym(Sym a, Sym b) {
            if (a == b) return true;
            if (a == null || b == null) return false;
            if (a.getClass() != b.getClass()) return false;
            if (a instanceof Const) return Double.compare(((Const) a).value, ((Const) b).value) == 0;
            if (a instanceof Var)   return ((Var) a).name.equals(((Var) b).name);
            if (a instanceof Add)   return equalsSym(((Add) a).left, ((Add) b).left) && equalsSym(((Add) a).right, ((Add) b).right);
            if (a instanceof Mul)   return equalsSym(((Mul) a).left, ((Mul) b).left) && equalsSym(((Mul) a).right, ((Mul) b).right);
            if (a instanceof Div)   return equalsSym(((Div) a).num, ((Div) b).num) && equalsSym(((Div) a).den, ((Div) b).den);
            if (a instanceof Pow)   return equalsSym(((Pow) a).base, ((Pow) b).base) && equalsSym(((Pow) a).exp, ((Pow) b).exp);
            if (a instanceof Func)  return ((Func) a).name.equals(((Func) b).name) && equalsSym(((Func) a).arg, ((Func) b).arg);
            return a.toString().equals(b.toString());
        }
    }
    // ---------------- INTEGRATION TAB ----------------
    private VBox createIntegrationTab() {
        TabPane tp = new TabPane();
        tp.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        // Single Integral Tab
        VBox singleRoot = new VBox(10);
        singleRoot.setPadding(new Insets(12));
        TextField exprS = new TextField();
        exprS.setPromptText("Enter f(x), e.g. x^2 * sin(x)");
        TextField lowS = new TextField(); lowS.setPromptText("Lower limit (optional)");
        TextField upS = new TextField();  upS.setPromptText("Upper limit (optional)");
        Button btnS = new Button("Integrate (Single)");
        TextArea outS = new TextArea(); outS.setWrapText(true); outS.setEditable(false); outS.setPrefRowCount(20);
        btnS.setOnAction(ev -> outS.setText(integrateSingleSteps(exprS.getText(), lowS.getText(), upS.getText())));
        singleRoot.getChildren().addAll(new Label("Single Integral ∫ f(x) dx"), exprS, new HBox(10, lowS, upS), btnS, outS);

        // Double Integral Tab
        VBox doubleRoot = new VBox(10);
        doubleRoot.setPadding(new Insets(12));
        TextField exprD = new TextField();
        exprD.setPromptText("Enter f(x,y), e.g. x^2 + y");
        ComboBox<String> innerVar = new ComboBox<>();
        innerVar.getItems().addAll("x", "y");
        innerVar.setValue("x");
        ComboBox<String> outerVar = new ComboBox<>();
        outerVar.getItems().addAll("y", "x");
        outerVar.setValue("y");
        innerVar.valueProperty().addListener((obs, oldV, newV) -> {
            if (newV.equals(outerVar.getValue())) outerVar.setValue(newV.equals("x") ? "y" : "x");
        });
        outerVar.valueProperty().addListener((obs, oldV, newV) -> {
            if (newV.equals(innerVar.getValue())) innerVar.setValue(newV.equals("x") ? "y" : "x");
        });
        TextField innerL = new TextField(); innerL.setPromptText("Inner lower (optional)");
        TextField innerU = new TextField(); innerU.setPromptText("Inner upper (optional)");
        TextField outerL = new TextField(); outerL.setPromptText("Outer lower (optional)");
        TextField outerU = new TextField(); outerU.setPromptText("Outer upper (optional)");
        Button btnD = new Button("Integrate (Double)");
        TextArea outD = new TextArea(); outD.setWrapText(true); outD.setEditable(false); outD.setPrefRowCount(24);
        btnD.setOnAction(ev -> outD.setText(integrateDoubleSteps(exprD.getText(), innerVar.getValue(), outerVar.getValue(),
                innerL.getText(), innerU.getText(), outerL.getText(), outerU.getText())));
        doubleRoot.getChildren().addAll(new Label("Double Integral ∬ f(x,y)"), exprD,
                new HBox(10, new Label("Order:"), innerVar, outerVar),
                new HBox(10, new Label("Inner:"), innerL, innerU),
                new HBox(10, new Label("Outer:"), outerL, outerU), btnD, outD);

        // Triple Integral Tab
        VBox tripleRoot = new VBox(10);
        tripleRoot.setPadding(new Insets(12));
        TextField exprT = new TextField();
        exprT.setPromptText("Enter f(x,y,z), e.g. x*y + z^2");
        ComboBox<String> var1 = new ComboBox<>(); var1.getItems().addAll("x", "y", "z"); var1.setValue("x");
        ComboBox<String> var2 = new ComboBox<>(); var2.getItems().addAll("y", "x", "z"); var2.setValue("y");
        ComboBox<String> var3 = new ComboBox<>(); var3.getItems().addAll("z", "x", "y"); var3.setValue("z");
        TextField low1 = new TextField(); low1.setPromptText("Var1 lower (optional)");
        TextField up1 = new TextField();  up1.setPromptText("Var1 upper (optional)");
        TextField low2 = new TextField(); low2.setPromptText("Var2 lower (optional)");
        TextField up2 = new TextField();  up2.setPromptText("Var2 upper (optional)");
        TextField low3 = new TextField(); low3.setPromptText("Var3 lower (optional)");
        TextField up3 = new TextField();  up3.setPromptText("Var3 upper (optional)");
        Button btnT = new Button("Integrate (Triple)");
        TextArea outT = new TextArea(); outT.setWrapText(true); outT.setEditable(false); outT.setPrefRowCount(30);
        btnT.setOnAction(ev -> outT.setText(integrateTripleSteps(exprT.getText(), var1.getValue(), var2.getValue(), var3.getValue(),
                low1.getText(), up1.getText(), low2.getText(), up2.getText(), low3.getText(), up3.getText())));
        tripleRoot.getChildren().addAll(new Label("Triple Integral ∭ f(x,y,z)"), exprT,
                new HBox(10, var1, var2, var3), new HBox(10, low1, up1, low2, up2, low3, up3), btnT, outT);

        tp.getTabs().addAll(new Tab("Single", singleRoot), new Tab("Double", doubleRoot), new Tab("Triple", tripleRoot));

        VBox v = new VBox(tp);
        return v;
    }

    // ---------------- Integration Logic (copied from your sample.java) ----------------
    private ExprEvaluator newEngineOrMsg(StringBuilder out) {
        try {
            return new ExprEvaluator(false, (short) 10000);
        } catch (Throwable t) {
            out.append("Symja not available. Please add required jars.");
            return null;
        }
    }
    private static String s(IExpr e) { return (e == null) ? "⟂(error)" : e.toString(); }

        // ---------- Single integral logic ----------
    private String integrateSingleSteps(String expr, String lower, String upper) {
        StringBuilder sb = new StringBuilder();
        ExprEvaluator eng = newEngineOrMsg(sb);
        if (eng == null) return sb.toString();
        expr = expr.trim();

        boolean isDefinite = !lower.trim().isEmpty() && !upper.trim().isEmpty();

        if (!isDefinite) {
            sb.append("Indefinite Integral\n");
            sb.append("Given:  ∫ ").append(expr).append(" dx\n\n");

            IExpr F = eng.eval("Integrate(" + expr + ", x)");
            sb.append("Step 1: Find an antiderivative (with respect to x)\n");
            sb.append("        F(x) = ").append(s(F)).append("\n\n");

            IExpr dCheck = eng.eval("D(" + s(F) + ", x)");
            IExpr checkS = eng.eval("Simplify((" + s(dCheck) + ") - (" + expr + "))");

            sb.append("Step 2: Verify by differentiation\n");
            sb.append("        d/dx F(x) = ").append(s(dCheck)).append("\n");
            sb.append("        Simplify(dF/dx - f(x)) = ").append(s(checkS)).append("\n\n");

            sb.append("Final Answer:\n");
            sb.append("∫ ").append(expr).append(" dx = ").append(s(F)).append(" + C");
            return sb.toString();
        } else {
            sb.append("Definite Integral\n");
            sb.append("Given:  ∫[").append(lower).append(" → ").append(upper)
              .append("] ").append(expr).append(" dx\n\n");

            IExpr F = eng.eval("Integrate(" + expr + ", x)");
            sb.append("Step 1: Find an antiderivative (with respect to x)\n");
            sb.append("        F(x) = ").append(s(F)).append("\n\n");

            IExpr Fu = eng.eval("(" + s(F) + ") /. x -> (" + upper + ")");
            IExpr Fl = eng.eval("(" + s(F) + ") /. x -> (" + lower + ")");
            IExpr diff = eng.eval("(" + s(Fu) + ") - (" + s(Fl) + ")");
            IExpr simp = eng.eval("Simplify(" + s(diff) + ")");

            sb.append("Step 2: Evaluate at bounds\n");
            sb.append("        F(").append(upper).append(") = ").append(s(Fu)).append("\n");
            sb.append("        F(").append(lower).append(") = ").append(s(Fl)).append("\n\n");

            sb.append("Step 3: Subtract upper - lower\n");
            sb.append("        F(").append(upper).append(") - F(").append(lower).append(") = ").append(s(diff)).append("\n\n");

            sb.append("Step 4: Simplify\n");
            sb.append("        = ").append(s(simp)).append("\n\n");

            sb.append("Final Answer:\n");
            sb.append("∫[").append(lower).append(" → ").append(upper).append("] ")
              .append(expr).append(" dx = ").append(s(simp));
            return sb.toString();
        }
    }

    

        // ---------- Double integral logic ----------
    private String integrateDoubleSteps(
            String expr,
            String innerVar, String outerVar,
            String innerL, String innerU,
            String outerL, String outerU
    ) {
        StringBuilder sb = new StringBuilder();
        ExprEvaluator eng = newEngineOrMsg(sb);
        if (eng == null) return sb.toString();

        expr   = expr.trim();
        innerVar = innerVar.trim();
        outerVar = outerVar.trim();

        boolean innerDef = !innerL.trim().isEmpty() && !innerU.trim().isEmpty();
        boolean outerDef = !outerL.trim().isEmpty() && !outerU.trim().isEmpty();

        sb.append("Double Integral (order: d").append(innerVar).append(" then d").append(outerVar).append(")\n");
        if (innerDef && outerDef) {
            sb.append("Given:  ∬ ").append(expr)
              .append(" d").append(innerVar).append(" d").append(outerVar)
              .append(" with ").append(innerVar).append(" ∈ [").append(innerL).append(", ").append(innerU).append("], ")
              .append(outerVar).append(" ∈ [").append(outerL).append(", ").append(outerU).append("]\n\n");
        } else if (innerDef) {
            sb.append("Given:  ∫ ( ∫ ").append(expr)
              .append(" d").append(innerVar).append(" from ").append(innerL).append(" to ").append(innerU).append(" ) d").append(outerVar)
              .append("  (outer integral is indefinite)\n\n");
        } else if (outerDef) {
            sb.append("Given:  ∫ ( ∫ ").append(expr)
              .append(" d").append(innerVar).append(" ) d").append(outerVar)
              .append(" from ").append(outerL).append(" to ").append(outerU)
              .append("  (inner integral is indefinite)\n\n");
        } else {
            sb.append("Given:  ∬ ").append(expr)
              .append(" d").append(innerVar).append(" d").append(outerVar)
              .append(" (both indefinite)\n\n");
        }

        // Step 1: Integrate w.r.t inner variable
        IExpr F_inner_indef = eng.eval("Integrate(" + expr + ", " + innerVar + ")");
        sb.append("Step 1: Integrate w.r.t ").append(innerVar).append("\n");
        sb.append("        F(").append(innerVar).append(", ").append(outerVar).append(") = ").append(s(F_inner_indef)).append("\n\n");

        IExpr after_inner;
        if (innerDef) {
            IExpr Fu = eng.eval("(" + s(F_inner_indef) + ") /. " + innerVar + " -> (" + innerU + ")");
            IExpr Fl = eng.eval("(" + s(F_inner_indef) + ") /. " + innerVar + " -> (" + innerL + ")");
            IExpr diff = eng.eval("(" + s(Fu) + ") - (" + s(Fl) + ")");
            IExpr simp = eng.eval("Simplify(" + s(diff) + ")");
            after_inner = simp;

            sb.append("Step 2: Apply inner bounds for ").append(innerVar).append("\n");
            sb.append("        F(").append(innerU).append(", ").append(outerVar).append(") = ").append(s(Fu)).append("\n");
            sb.append("        F(").append(innerL).append(", ").append(outerVar).append(") = ").append(s(Fl)).append("\n");
            sb.append("        Subtract: ").append(s(diff)).append("\n");
            sb.append("        Simplify: ").append(s(simp)).append("\n\n");
        } else {
            after_inner = F_inner_indef;
        }

        // Step 3: Integrate w.r.t outer variable
        IExpr outer_indef = eng.eval("Integrate(" + s(after_inner) + ", " + outerVar + ")");
        sb.append("Step 3: Integrate w.r.t ").append(outerVar).append("\n");
        sb.append("        G(").append(outerVar).append(") = ").append(s(outer_indef)).append("\n\n");

        IExpr finalRes;
        if (outerDef) {
            IExpr Gu = eng.eval("(" + s(outer_indef) + ") /. " + outerVar + " -> (" + outerU + ")");
            IExpr Gl = eng.eval("(" + s(outer_indef) + ") /. " + outerVar + " -> (" + outerL + ")");
            IExpr diff = eng.eval("(" + s(Gu) + ") - (" + s(Gl) + ")");
            IExpr simp = eng.eval("Simplify(" + s(diff) + ")");
            finalRes = simp;

            sb.append("Step 4: Apply outer bounds for ").append(outerVar).append("\n");
            sb.append("        G(").append(outerU).append(") = ").append(s(Gu)).append("\n");
            sb.append("        G(").append(outerL).append(") = ").append(s(Gl)).append("\n");
            sb.append("        Subtract: ").append(s(diff)).append("\n");
            sb.append("        Simplify: ").append(s(simp)).append("\n\n");

            sb.append("Final Answer:\n");
            sb.append("∬ ").append(expr)
              .append(" d").append(innerVar).append(" d").append(outerVar)
              .append(" = ").append(s(finalRes));
        } else {
            finalRes = outer_indef;
            sb.append("Final Answer (indefinite outer):\n");
            sb.append("∫ ( ").append(s(after_inner)).append(" ) d").append(outerVar)
              .append(" = ").append(s(finalRes)).append(" + C");
        }

        return sb.toString();
    }

    
    
    // ---------- Triple integral logic ----------
private String integrateTripleSteps(
        String expr,
        String innerVar, String middleVar, String outerVar,
        String innerL, String innerU,
        String middleL, String middleU,
        String outerL, String outerU
) {
    StringBuilder sb = new StringBuilder();
    ExprEvaluator eng = newEngineOrMsg(sb);
    if (eng == null) return sb.toString();

    expr = expr.trim();
    innerVar = innerVar.trim(); middleVar = middleVar.trim(); outerVar = outerVar.trim();

    boolean innerDef = !innerL.trim().isEmpty() && !innerU.trim().isEmpty();
    boolean middleDef = !middleL.trim().isEmpty() && !middleU.trim().isEmpty();
    boolean outerDef = !outerL.trim().isEmpty() && !outerU.trim().isEmpty();

    sb.append("Triple Integral (order: d").append(innerVar).append(" → d").append(middleVar)
      .append(" → d").append(outerVar).append(")\n");

    // Step 1: integrate w.r.t inner variable
    IExpr F_inner = eng.eval("Integrate(" + expr + ", " + innerVar + ")");
    sb.append("Step 1: Integrate w.r.t ").append(innerVar).append("\n");
    sb.append("  F(").append(innerVar).append(", ... ) = ").append(s(F_inner)).append("\n\n");

    IExpr afterInner = F_inner;
    if (innerDef) {
        IExpr Fu = eng.eval("(" + s(F_inner) + ") /. " + innerVar + " -> (" + innerU + ")");
        IExpr Fl = eng.eval("(" + s(F_inner) + ") /. " + innerVar + " -> (" + innerL + ")");
        IExpr diff = eng.eval("(" + s(Fu) + ") - (" + s(Fl) + ")");
        IExpr simp = eng.eval("Simplify(" + s(diff) + ")");
        afterInner = simp;
        sb.append("Step 2: Apply inner bounds for ").append(innerVar).append("\n");
        sb.append("  F(").append(innerU).append(") - F(").append(innerL).append(") = ").append(s(simp)).append("\n\n");
    }

    // Step 2: integrate w.r.t middle variable
    IExpr F_middle = eng.eval("Integrate(" + s(afterInner) + ", " + middleVar + ")");
    sb.append("Step 3: Integrate w.r.t ").append(middleVar).append("\n");
    sb.append("  G(").append(middleVar).append(", ... ) = ").append(s(F_middle)).append("\n\n");

    IExpr afterMiddle = F_middle;
    if (middleDef) {
        IExpr Mu = eng.eval("(" + s(F_middle) + ") /. " + middleVar + " -> (" + middleU + ")");
        IExpr Ml = eng.eval("(" + s(F_middle) + ") /. " + middleVar + " -> (" + middleL + ")");
        IExpr diff = eng.eval("(" + s(Mu) + ") - (" + s(Ml) + ")");
        IExpr simp = eng.eval("Simplify(" + s(diff) + ")");
        afterMiddle = simp;
        sb.append("Step 4: Apply middle bounds for ").append(middleVar).append("\n");
        sb.append("  G(").append(middleU).append(") - G(").append(middleL).append(") = ").append(s(simp)).append("\n\n");
    }

    // Step 3: integrate w.r.t outer variable
    IExpr F_outer = eng.eval("Integrate(" + s(afterMiddle) + ", " + outerVar + ")");
    sb.append("Step 5: Integrate w.r.t ").append(outerVar).append("\n");
    sb.append("  H(").append(outerVar).append(") = ").append(s(F_outer)).append("\n\n");

    IExpr finalRes = F_outer;
    if (outerDef) {
        IExpr Ou = eng.eval("(" + s(F_outer) + ") /. " + outerVar + " -> (" + outerU + ")");
        IExpr Ol = eng.eval("(" + s(F_outer) + ") /. " + outerVar + " -> (" + outerL + ")");
        IExpr diff = eng.eval("(" + s(Ou) + ") - (" + s(Ol) + ")");
        IExpr simp = eng.eval("Simplify(" + s(diff) + ")");
        finalRes = simp;
        sb.append("Step 6: Apply outer bounds for ").append(outerVar).append("\n");
        sb.append("  H(").append(outerU).append(") - H(").append(outerL).append(") = ").append(s(simp)).append("\n\n");
        sb.append("Final Answer (definite triple integral):\n");
        sb.append("∭ ").append(expr).append(" d").append(innerVar).append(" d").append(middleVar)
          .append(" d").append(outerVar).append(" = ").append(s(finalRes));
    } else {
        sb.append("Final Answer (outer indefinite):\n");
        sb.append("∬ ( ").append(s(afterMiddle)).append(" ) d").append(outerVar).append(" = ").append(s(finalRes)).append(" + C");
    }

    return sb.toString();
}
}
