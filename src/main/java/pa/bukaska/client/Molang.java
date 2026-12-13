package pa.bukaska.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Small Molang interpreter (enough for Bedrock entity animations / controllers: math.*, query.*, variable.*, ?:, &&, ||, comparisons, assignments). */
public final class Molang {
    public interface Ctx {
        double get(String name);
        void set(String name, double value);
        double query(String name, double[] args);
    }

    public abstract static class Node {
        public abstract double eval(Ctx c);
    }

    public static final Node ZERO = new Node() { public double eval(Ctx c) { return 0; } };

    public static Node compile(String src) {
        try {
            return new Parser(src).parseProgram();
        } catch (RuntimeException e) {
            return ZERO;
        }
    }

    public static Node constant(double v) { return new Node() { public double eval(Ctx c) { return v; } }; }

    // ----------------------------------------------------------------------------------------------- parser
    private static final class Parser {
        private final String s; private int i;
        Parser(String s) { this.s = s.trim(); }

        Node parseProgram() {
            List<Node> stmts = new ArrayList<>();
            boolean hasReturn = false;
            while (true) {
                skip();
                if (i >= s.length()) break;
                if (s.startsWith("return", i) && !Character.isLetterOrDigit(i + 6 < s.length() ? s.charAt(i + 6) : ' ')) { i += 6; hasReturn = true; }
                stmts.add(parseStatement());
                skip();
                if (i < s.length() && s.charAt(i) == ';') i++; else break;
            }
            final boolean ret = hasReturn;
            final Node[] arr = stmts.toArray(new Node[0]);
            if (arr.length == 1) return arr[0];
            return new Node() {
                public double eval(Ctx c) { double r = 0; for (Node n : arr) r = n.eval(c); return r; }
            };
        }

        Node parseStatement() {
            int save = i;
            skip();
            String id = tryIdent();
            if (id != null) {
                skip();
                if (i < s.length() && s.charAt(i) == '=' && (i + 1 >= s.length() || s.charAt(i + 1) != '=')) {
                    i++;
                    Node rhs = parseTernary();
                    String key = normalize(id);
                    return new Node() { public double eval(Ctx c) { double v = rhs.eval(c); c.set(key, v); return v; } };
                }
            }
            i = save;
            return parseTernary();
        }

        Node parseTernary() {
            Node cond = parseOr();
            skip();
            if (i < s.length() && s.charAt(i) == '?' && (i + 1 >= s.length() || s.charAt(i + 1) != '?')) {
                i++;
                Node a = parseTernary();
                skip();
                Node b = ZERO;
                if (i < s.length() && s.charAt(i) == ':') { i++; b = parseTernary(); }
                final Node bb = b;
                return new Node() { public double eval(Ctx c) { return cond.eval(c) != 0 ? a.eval(c) : bb.eval(c); } };
            }
            if (s.startsWith("??", i)) {
                i += 2;
                Node b = parseTernary();
                return new Node() { public double eval(Ctx c) { double v = cond.eval(c); return v != 0 ? v : b.eval(c); } };
            }
            return cond;
        }

        Node parseOr() {
            Node l = parseAnd();
            while (true) { skip(); if (s.startsWith("||", i)) { i += 2; Node r = parseAnd(); Node ll = l; l = new Node() { public double eval(Ctx c) { return (ll.eval(c) != 0 || r.eval(c) != 0) ? 1 : 0; } }; } else return l; }
        }

        Node parseAnd() {
            Node l = parseEq();
            while (true) { skip(); if (s.startsWith("&&", i)) { i += 2; Node r = parseEq(); Node ll = l; l = new Node() { public double eval(Ctx c) { return (ll.eval(c) != 0 && r.eval(c) != 0) ? 1 : 0; } }; } else return l; }
        }

        Node parseEq() {
            Node l = parseCmp();
            while (true) {
                skip();
                if (s.startsWith("==", i)) { i += 2; Node r = parseCmp(); Node ll = l; l = new Node() { public double eval(Ctx c) { return ll.eval(c) == r.eval(c) ? 1 : 0; } }; }
                else if (s.startsWith("!=", i)) { i += 2; Node r = parseCmp(); Node ll = l; l = new Node() { public double eval(Ctx c) { return ll.eval(c) != r.eval(c) ? 1 : 0; } }; }
                else return l;
            }
        }

        Node parseCmp() {
            Node l = parseAdd();
            while (true) {
                skip();
                final Node ll = l;
                if (s.startsWith("<=", i)) { i += 2; Node r = parseAdd(); l = new Node() { public double eval(Ctx c) { return ll.eval(c) <= r.eval(c) ? 1 : 0; } }; }
                else if (s.startsWith(">=", i)) { i += 2; Node r = parseAdd(); l = new Node() { public double eval(Ctx c) { return ll.eval(c) >= r.eval(c) ? 1 : 0; } }; }
                else if (i < s.length() && s.charAt(i) == '<') { i++; Node r = parseAdd(); l = new Node() { public double eval(Ctx c) { return ll.eval(c) < r.eval(c) ? 1 : 0; } }; }
                else if (i < s.length() && s.charAt(i) == '>') { i++; Node r = parseAdd(); l = new Node() { public double eval(Ctx c) { return ll.eval(c) > r.eval(c) ? 1 : 0; } }; }
                else return l;
            }
        }

        Node parseAdd() {
            Node l = parseMul();
            while (true) {
                skip();
                final Node ll = l;
                if (i < s.length() && s.charAt(i) == '+') { i++; Node r = parseMul(); l = new Node() { public double eval(Ctx c) { return ll.eval(c) + r.eval(c); } }; }
                else if (i < s.length() && s.charAt(i) == '-') { i++; Node r = parseMul(); l = new Node() { public double eval(Ctx c) { return ll.eval(c) - r.eval(c); } }; }
                else return l;
            }
        }

        Node parseMul() {
            Node l = parseUnary();
            while (true) {
                skip();
                final Node ll = l;
                if (i < s.length() && s.charAt(i) == '*') { i++; Node r = parseUnary(); l = new Node() { public double eval(Ctx c) { return ll.eval(c) * r.eval(c); } }; }
                else if (i < s.length() && s.charAt(i) == '/') { i++; Node r = parseUnary(); l = new Node() { public double eval(Ctx c) { double d = r.eval(c); return d == 0 ? 0 : ll.eval(c) / d; } }; }
                else return l;
            }
        }

        Node parseUnary() {
            skip();
            if (i < s.length() && s.charAt(i) == '-') { i++; Node n = parseUnary(); return new Node() { public double eval(Ctx c) { return -n.eval(c); } }; }
            if (i < s.length() && s.charAt(i) == '+') { i++; return parseUnary(); }
            if (i < s.length() && s.charAt(i) == '!') { i++; Node n = parseUnary(); return new Node() { public double eval(Ctx c) { return n.eval(c) == 0 ? 1 : 0; } }; }
            return parsePrimary();
        }

        Node parsePrimary() {
            skip();
            if (i >= s.length()) throw new RuntimeException("eof");
            char ch = s.charAt(i);
            if (ch == '(') { i++; Node n = parseTernary(); skip(); if (i < s.length() && s.charAt(i) == ')') i++; return n; }
            if (ch == '\'') { int e = s.indexOf('\'', i + 1); i = e < 0 ? s.length() : e + 1; return ZERO; }
            if (Character.isDigit(ch) || ch == '.') {
                int st = i;
                while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
                double v = Double.parseDouble(s.substring(st, i));
                if (i < s.length() && (s.charAt(i) == 'f' || s.charAt(i) == 'F')) i++;
                return constant(v);
            }
            String id = tryIdent();
            if (id == null) throw new RuntimeException("bad token at " + i + " in " + s);
            skip();
            if (i < s.length() && s.charAt(i) == '(') {
                i++;
                List<Node> args = new ArrayList<>();
                skip();
                if (i < s.length() && s.charAt(i) == ')') i++;
                else {
                    while (true) {
                        args.add(parseTernary());
                        skip();
                        if (i < s.length() && s.charAt(i) == ',') { i++; continue; }
                        if (i < s.length() && s.charAt(i) == ')') i++;
                        break;
                    }
                }
                return call(normalize(id), args.toArray(new Node[0]));
            }
            String low = id.toLowerCase(Locale.ROOT);
            if (low.equals("true")) return constant(1);
            if (low.equals("false")) return constant(0);
            String key = normalize(id);
            if (key.equals("math.pi")) return constant(Math.PI);
            if (key.startsWith("query.")) return new Node() { public double eval(Ctx c) { return c.query(key.substring(6), new double[0]); } };
            return new Node() { public double eval(Ctx c) { return c.get(key); } };
        }

        String tryIdent() {
            skip();
            int st = i;
            while (i < s.length() && (Character.isLetterOrDigit(s.charAt(i)) || s.charAt(i) == '_' || s.charAt(i) == '.')) i++;
            if (i == st || Character.isDigit(s.charAt(st))) { i = st; return null; }
            return s.substring(st, i);
        }

        void skip() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }
    }

    static String normalize(String id) {
        String l = id.toLowerCase(Locale.ROOT);
        if (l.startsWith("v.")) return "variable." + l.substring(2);
        if (l.startsWith("q.")) return "query." + l.substring(2);
        if (l.startsWith("t.")) return "temp." + l.substring(2);
        if (l.startsWith("c.")) return "context." + l.substring(2);
        return l;
    }

    private static final java.util.Random RNG = new java.util.Random();

    private static Node call(String name, Node[] a) {
        final String n = name;
        if (n.startsWith("query.")) {
            final String q = n.substring(6);
            return new Node() { public double eval(Ctx c) { double[] v = new double[a.length]; for (int k = 0; k < a.length; k++) v[k] = a[k].eval(c); return c.query(q, v); } };
        }
        return new Node() {
            public double eval(Ctx c) {
                double x = a.length > 0 ? a[0].eval(c) : 0, y = a.length > 1 ? a[1].eval(c) : 0, z = a.length > 2 ? a[2].eval(c) : 0;
                switch (n) {
                    case "math.sin": return Math.sin(Math.toRadians(x));
                    case "math.cos": return Math.cos(Math.toRadians(x));
                    case "math.asin": return Math.toDegrees(Math.asin(x));
                    case "math.acos": return Math.toDegrees(Math.acos(x));
                    case "math.atan": return Math.toDegrees(Math.atan(x));
                    case "math.atan2": return Math.toDegrees(Math.atan2(x, y));
                    case "math.abs": return Math.abs(x);
                    case "math.sqrt": return Math.sqrt(Math.max(0, x));
                    case "math.pow": return Math.pow(x, y);
                    case "math.exp": return Math.exp(x);
                    case "math.ln": return Math.log(x);
                    case "math.min": return Math.min(x, y);
                    case "math.max": return Math.max(x, y);
                    case "math.floor": return Math.floor(x);
                    case "math.ceil": return Math.ceil(x);
                    case "math.round": return Math.round(x);
                    case "math.trunc": return x < 0 ? Math.ceil(x) : Math.floor(x);
                    case "math.sign": return Math.signum(x);
                    case "math.mod": return y == 0 ? 0 : x % y;
                    case "math.clamp": return Math.max(y, Math.min(z, x));
                    case "math.lerp": return x + (y - x) * z;
                    case "math.lerprotate": { double d = ((y - x) % 360 + 540) % 360 - 180; return x + d * z; }
                    case "math.random": return x + RNG.nextDouble() * (y - x);
                    case "math.die_roll": { double s = 0; for (int k = 0; k < (int) x; k++) s += y + RNG.nextDouble() * (z - y); return s; }
                    case "math.hermite_blend": return 3 * x * x - 2 * x * x * x;
                    default: return 0;
                }
            }
        };
    }

    private Molang() {}
}
