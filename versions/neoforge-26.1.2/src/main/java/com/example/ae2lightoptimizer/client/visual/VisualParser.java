package com.example.ae2lightoptimizer.client.visual;

import com.example.ae2lightoptimizer.factory.FactoryCompiler;
import com.example.ae2lightoptimizer.factory.FactorySelector;
import com.example.ae2lightoptimizer.factory.SfmSyntax;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import static com.example.ae2lightoptimizer.client.visual.VisualAst.*;

/** Tolerant structural parser for the visual layer. It never changes source and records exact spans. */
public final class VisualParser {
    private VisualParser() {}

    public static final class ParseException extends RuntimeException {
        public final int line;
        public ParseException(int line, String message) { super("Line " + line + ": " + message); this.line = line; }
    }

    public record Result(Dialect dialect, List<Node> root, String error) {
        public boolean ok() { return error == null; }
    }

    public static Dialect detect(String source) {
        return SfmSyntax.recognizes(source == null ? "" : source) ? Dialect.SFM : Dialect.NATIVE;
    }

    public static Result parse(String source) {
        if (source == null) source = "";
        Dialect dialect = detect(source);
        try {
            List<Node> root = dialect == Dialect.SFM ? new SfmReader(source).parse() : new NativeReader(source).parse();
            return new Result(dialect, root, null);
        } catch (ParseException e) {
            return new Result(dialect, new ArrayList<>(), e.getMessage());
        } catch (RuntimeException e) {
            return new Result(dialect, new ArrayList<>(), e.getMessage() == null ? e.toString() : e.getMessage());
        }
    }

    static ParseException error(int line, String message) { return new ParseException(line, message); }

    /** Same masking rules and offsets as FactorySourceComments; comments become spaces, newlines stay. */
    static String maskComments(String source, boolean sfm) {
        var chars = new StringBuilder(source);
        boolean quoted = false, first = true;
        for (int i = 0; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '\n' || c == '\r') { first = true; continue; }
            if (quoted) {
                if (c == '\\' && i + 1 < source.length() && source.charAt(i + 1) == '"') i++;
                else if (c == '"') quoted = false;
                continue;
            }
            boolean slash = source.startsWith("//", i);
            boolean hash = c == '#' && (first || i + 1 == source.length() || Character.isWhitespace(source.charAt(i + 1)));
            boolean existing = sfm ? source.startsWith("--", i) : hash;
            if (slash || existing) {
                while (i < source.length() && source.charAt(i) != '\n' && source.charAt(i) != '\r') {
                    if (slash || !sfm) chars.setCharAt(i, ' ');
                    i++;
                }
                i--;
                continue;
            }
            if (c == '"') quoted = true;
            if (!Character.isWhitespace(c)) first = false;
        }
        return chars.toString();
    }

    private static final Set<String> FACES = Set.of("up", "down", "north", "south", "east", "west");

    static void checkIdentifier(String value, int line) {
        if (value.length() > 128 || value.matches("[PO][0-9]*") || !value.matches("[\\p{L}_][\\p{L}\\p{N}_]*")
                || FactoryCompiler.RESERVED.contains(value)) throw error(line, "Invalid or reserved name: " + value);
    }

    static void checkTagExpression(String value, int line) {
        if (value == null || value.isBlank()) throw error(line, "Missing machine tag");
        for (String part : value.split("&", -1)) {
            String name = part.strip();
            if (name.isEmpty()) throw error(line, "Invalid machine tag expression: " + value);
            if (!name.equals("source") && !name.equals("storage")) checkIdentifier(name, line);
        }
    }

    static long positiveLong(String value, int line) {
        try { long n = Long.parseLong(value); if (n > 0) return n; } catch (NumberFormatException ignored) { }
        throw error(line, "Expected positive 64-bit integer");
    }

    static long parseNonnegative(String value, int line) {
        try { long n = Long.parseLong(value); if (n >= 0) return n; } catch (NumberFormatException ignored) { }
        throw error(line, "Expected nonnegative 64-bit integer");
    }

    private record Trimmed(String text, int start, int end, Span span) {}

    private static Trimmed trimSpanAt(String raw, int absStart) {
        String stripped = raw.stripLeading();
        int lead = raw.length() - stripped.length();
        String text = stripped.stripTrailing();
        int start = absStart + lead;
        int end = start + text.length();
        return new Trimmed(text, start, end, new Span(start, end));
    }

    private static List<Span> wordSpans(String text, int absStart) {
        var result = new ArrayList<Span>();
        var m = Pattern.compile("\\S+").matcher(text);
        while (m.find()) result.add(new Span(absStart + m.start(), absStart + m.end()));
        return result;
    }

    /* ======================= Native indentation language ======================= */

    private static final class NativeReader {
        private record Line(int indent, String text, int number, int textStart) {}
        final String source;
        final List<Line> lines = new ArrayList<>();
        int cursor, depth;

        NativeReader(String source) {
            this.source = source;
            String masked = maskComments(source, false);
            String[] rawLines = masked.split("\n", -1);
            int offset = 0;
            for (int i = 0; i < rawLines.length; i++) {
                String raw = rawLines[i];
                int lineStart = offset;
                offset += raw.length() + 1;
                if (raw.contains("\t")) throw error(i + 1, "Use spaces, not tabs, for indentation");
                String leading = raw.stripLeading();
                int indent = raw.length() - leading.length();
                String text = leading.stripTrailing();
                if (!text.isEmpty() && !text.startsWith("#")) lines.add(new Line(indent, text, i + 1, lineStart + indent));
            }
        }

        List<Node> parse() {
            List<Node> items = parseBlock(0, false);
            return items;
        }

        List<Node> child(Line parent) {
            if (cursor >= lines.size() || lines.get(cursor).indent <= parent.indent) return new ArrayList<>();
            if (depth >= 64) throw error(parent.number, "Code blocks nest more than 64 levels");
            depth++;
            try { return parseBlock(lines.get(cursor).indent, true); } finally { depth--; }
        }

        List<Node> parseBlock(int indent, boolean nested) {
            var items = new ArrayList<Node>();
            while (cursor < lines.size()) {
                Line line = lines.get(cursor);
                if (line.indent < indent) return items;
                if (line.indent > indent) throw error(line.number, "Unexpected indentation");
                String text = line.text;
                if (text.equals("end") || text.equals("else") || text.startsWith("else ")) {
                    if (!nested) throw error(line.number, "Unmatched " + text);
                    return items;
                }
                cursor++;
                items.add(statement(line, nested));
            }
            return items;
        }

        Node statement(Line line, boolean nested) {
            String text = line.text;
            Node node = parseLine(text, line.number, nested, line.textStart);
            if (node instanceof NativeIf || node instanceof NativeWhile) {
                List<Node> body;
                if (node instanceof NativeIf nif) {
                    nif.body = child(line);
                    nif.elseBody = null; nif.elseLine = 0;
                    if (cursor < lines.size() && lines.get(cursor).indent == line.indent
                            && (lines.get(cursor).text.equals("else") || lines.get(cursor).text.startsWith("else "))) {
                        Line otherwise = lines.get(cursor++);
                        nif.elseLine = otherwise.number;
                        if (otherwise.text.equals("else")) nif.elseBody = child(new Line(otherwise.indent, "else", otherwise.number, otherwise.textStart));
                        else {
                            String tail = otherwise.text.substring(5);
                            int lead = tail.length() - tail.stripLeading().length();
                            String syntheticText = tail.strip();
                            Line synthetic = new Line(line.indent, syntheticText, otherwise.number, otherwise.textStart + 5 + lead);
                            nif.elseBody = new ArrayList<>();
                            nif.elseBody.add(statement(synthetic, true));
                        }
                    }
                } else {
                    NativeWhile nwhile = (NativeWhile) node;
                    nwhile.body = child(line);
                }
                return node;
            }
            if (node instanceof NativeFunc func) {
                func.body = child(line);
                if (cursor < lines.size() && lines.get(cursor).indent == line.indent && lines.get(cursor).text.equals("end")) {
                    func.endLine = lines.get(cursor++).number;
                } else func.endLine = line.number;
                return func;
            }
            if (node instanceof NativeChannel channel) {
                channel.body = child(line);
                return channel;
            }
            return node;
        }

        Node parseLine(String text, int line, boolean nested, int textStart) {
            if (text.startsWith("import ")) {
                if (nested) throw error(line, "import must be at top level");
                var node = new NativeImport(null, line);
                int cursor = 7;
                while (true) {
                    int comma = text.indexOf(',', cursor);
                    int end = comma < 0 ? text.length() : comma;
                    Trimmed span = trimSpanAt(text.substring(cursor, end), textStart + cursor);
                    checkIdentifier(span.text, line);
                    node.tags.add(span.text); node.tagSpans.add(span.span);
                    if (comma < 0) break;
                    cursor = comma + 1;
                }
                node.listSpan = new Span(node.tagSpans.get(0).start(), node.tagSpans.get(node.tagSpans.size() - 1).end());
                return node;
            }
            if (text.startsWith("name ")) {
                if (nested || !text.matches("name \"[^\"]{1,128}\"")) throw error(line, "Expected top-level name \"Factory name\"");
                var node = new NativeName(null, line);
                node.value = text.substring(6, text.length() - 1);
                node.valueSpan = new Span(textStart + 6, textStart + text.length() - 1);
                return node;
            }
            if (text.startsWith("if ") || text.startsWith("while ")) {
                boolean loop = text.startsWith("while ");
                if (!text.endsWith(" do")) throw error(line, "Expected do after condition");
                int start = textStart + (loop ? 6 : 3);
                int end = textStart + text.length() - 3;
                String slice = source.substring(start, end);
                String stripped = slice.strip();
                if (stripped.isEmpty()) throw error(line, "Missing condition");
                int lead = slice.length() - slice.stripLeading().length();
                Span span = new Span(start + lead, start + lead + stripped.length());
                if (loop) { var node = new NativeWhile(null, line); node.condition = stripped; node.conditionSpan = span; return node; }
                var node = new NativeIf(null, line); node.condition = stripped; node.conditionSpan = span; return node;
            }
            if (text.startsWith("func ")) {
                Trimmed span = trimSpanAt(text.substring(5), textStart + 5);
                checkIdentifier(span.text, line);
                var node = new NativeFunc(null, line); node.name = span.text; node.nameSpan = span.span; return node;
            }
            if (text.equals("get") || text.equals("put") || text.startsWith("get ") || text.startsWith("put ")) {
                return parseTransfer(text, line, textStart);
            }
            if (text.startsWith("touch ") || text.startsWith("hit ")) return parseInteract(text, line, textStart);
            if (text.startsWith("wait ") || text.startsWith("redstone ")) return parseTimed(text, line, textStart);
            if (text.equals("done")) return new NativeSimple(null, line, "done");
            if (text.equals("channel")) return new NativeChannel(null, line);
            if (text.equals("break")) return new NativeSimple(null, line, "break");
            checkIdentifier(text, line);
            var call = new NativeCall(null, line); call.name = text; call.nameSpan = new Span(textStart, textStart + text.length()); return call;
        }

        NativeTransfer parseTransfer(String text, int line, int textStart) {
            boolean isGet = text.startsWith("get");
            String afterKeyword = text.substring(3);
            String afterStripped = afterKeyword.stripLeading();
            int restLead = afterKeyword.length() - afterStripped.length();
            int restStart = textStart + 3 + restLead;
            String rest = afterStripped;
            String separator = isGet ? " from " : " into ";
            int sepIndex = rest.indexOf(separator);
            if (sepIndex < 0 || rest.indexOf(separator, sepIndex + separator.length()) >= 0 || rest.substring(0, sepIndex).isBlank())
                throw error(line, "Expected resource " + (isGet ? "from" : "into") + " tag [on face]");
            String parts0 = rest.substring(0, sepIndex);
            String parts1 = rest.substring(sepIndex + separator.length());
            int parts1Abs = restStart + sepIndex + separator.length();
            var on = Pattern.compile(" on(?: +|$)").matcher(parts1);
            int onStart = -1, onEnd = -1;
            if (on.find()) {
                onStart = on.start(); onEnd = on.end();
                if (on.find()) throw error(line, "Invalid face clause");
            }
            String destRaw = onStart < 0 ? parts1 : parts1.substring(0, onStart);
            String face = onStart < 0 ? null : parts1.substring(onEnd).strip();
            String tag = destRaw.strip();
            if (!tag.equals("source") && !tag.equals("storage")) checkTagExpression(tag, line);
            if (onStart >= 0 && face.isEmpty()) throw error(line, "Unknown face: <empty>");
            if (face != null && !FACES.contains(face)) throw error(line, "Unknown face: " + face);
            Trimmed destSpan = trimSpanAt(destRaw, parts1Abs);
            Span faceSpan = null;
            if (onStart >= 0) {
                int faceAbsStart = parts1Abs + onEnd;
                Trimmed trimmedFace = trimSpanAt(parts1.substring(onEnd), faceAbsStart);
                faceSpan = trimmedFace.span;
            }
            Trimmed resSpan = trimSpanAt(parts0, restStart);
            int contentStart = resSpan.start;
            String resource = resSpan.text;
            boolean must = resource.startsWith("must ");
            if (must) {
                String afterMust = resource.substring(5);
                int lead = afterMust.length() - afterMust.stripLeading().length();
                resource = afterMust.stripLeading();
                contentStart = resSpan.start + 5 + lead;
            }
            String amount = null;
            Span amountSpan = null;
            String selectorText = resource;
            int selectorStart = contentStart;
            var quantity = Pattern.compile("^([0-9]+)\\s+(.+)$").matcher(resource);
            if (quantity.matches()) {
                String digits = quantity.group(1);
                positiveLong(digits, line);
                amount = Long.toString(Long.parseLong(digits));
                amountSpan = new Span(contentStart, contentStart + digits.length());
                int idx = digits.length();
                while (idx < resource.length() && Character.isWhitespace(resource.charAt(idx))) idx++;
                selectorText = resource.substring(idx);
                selectorStart = contentStart + idx;
            }
            if (must && amount == null) throw error(line, "must requires a positive quantity");
            String canonical;
            try { canonical = FactorySelector.parse(selectorText).canonical(); }
            catch (IllegalArgumentException e) { throw error(line, e.getMessage()); }
            var node = new NativeTransfer(null, line);
            node.get = isGet; node.must = must; node.amount = amount; node.amountSpan = amountSpan;
            node.selectorRaw = selectorText; node.selectorCanonical = canonical;
            node.selectorSpan = new Span(selectorStart, contentStart + resource.length());
            node.dest = tag; node.destSpan = destSpan.span; node.face = face; node.faceSpan = faceSpan;
            return node;
        }

        NativeInteract parseInteract(String text, int line, int textStart) {
            var pattern = Pattern.compile("^(touch|hit) +([^ ]+)(?: +on +([^ ]+))?(?: +using +([^ ]+) +in +([^ ]+))?(?: +holding +(.+))?$");
            var m = pattern.matcher(text);
            if (!m.matches()) throw error(line, "Expected touch/hit tag [on face] [using item in container] [holding key&key]");
            String face = m.group(3) == null ? "up" : m.group(3);
            if (!FACES.contains(face)) throw error(line, "Unknown face: " + face);
            var node = new NativeInteract(null, line);
            node.hit = m.group(1).equals("hit");
            node.target = m.group(2); node.targetSpan = new Span(textStart + m.start(2), textStart + m.end(2));
            if (m.group(3) != null) { node.faceSpan = new Span(textStart + m.start(3), textStart + m.end(3)); }
            node.face = face;
            if (m.group(4) != null) {
                String item = m.group(4);
                if (!Pattern.matches("(?:minecraft::item/)?[a-z0-9_.-]+:[a-z0-9_/.-]+|[PO](?:[1-9][0-9]*)?", item))
                    throw error(line, "using requires an item ID or a recipe reference");
                try { FactorySelector.parse(item); } catch (IllegalArgumentException e) { throw error(line, e.getMessage()); }
                node.usingItem = item; node.usingItemSpan = new Span(textStart + m.start(4), textStart + m.end(4));
                node.usingContainer = m.group(5); node.usingContainerSpan = new Span(textStart + m.start(5), textStart + m.end(5));
            }
            if (m.group(6) != null) {
                String raw = m.group(6);
                var keys = new LinkedHashSet<String>();
                for (String value : raw.split("&", -1)) {
                    String key = value.strip().toLowerCase(Locale.ROOT);
                    if (!Pattern.matches("[a-z0-9][a-z0-9_.-]*", key)) throw error(line, "Invalid held key: " + value);
                    keys.add(key);
                }
                node.holdingRaw = raw; node.holdingSpan = new Span(textStart + m.start(6), textStart + m.end(6));
                node.holdingCanonical = String.join("&", keys);
            }
            return node;
        }

        NativeTimed parseTimed(String text, int line, int textStart) {
            boolean redstone = text.startsWith("redstone ");
            String[] words = text.split(" +");
            if (words.length != (redstone ? 4 : 3)) throw error(line, "Expected " + (redstone ? "redstone tag number unit" : "wait number unit"));
            String value = words[redstone ? 2 : 1];
            positiveLong(value, line);
            String unit = words[words.length - 1];
            if (!Set.of("tick", "s", "min").contains(unit)) throw error(line, "Unknown time unit");
            List<Span> spans = wordSpans(text, textStart);
            var node = new NativeTimed(null, line);
            node.redstone = redstone; node.tag = redstone ? words[1] : "";
            node.value = value; node.unit = unit;
            node.valueSpan = spans.get(redstone ? 2 : 1);
            node.unitSpan = spans.get(spans.size() - 1);
            node.tagSpan = redstone ? spans.get(1) : null;
            return node;
        }
    }

    /* ======================= SFM format ======================= */

    private static final Set<String> SFM_STARTS = Set.of("input", "output", "from", "to", "if", "forget", "end", "else");

    private static final class SfmToken {
        final String text; final boolean quoted; final int line; final int start; final int end;
        SfmToken(String text, boolean quoted, int line, int start, int end) { this.text = text; this.quoted = quoted; this.line = line; this.start = start; this.end = end; }
        boolean is(String keyword) { return !quoted && text.equalsIgnoreCase(keyword); }
    }

    private static final class SfmReader {
        final String source;
        final List<SfmToken> tokens = new ArrayList<>();
        int cursor;

        SfmReader(String source) {
            this.source = source;
            String masked = maskComments(source, true);
            int line = 1;
            for (int p = 0; p < masked.length();) {
                char ch = masked.charAt(p);
                if (Character.isWhitespace(ch)) { if (ch == '\n') line++; p++; continue; }
                if (ch == '-' && p + 1 < masked.length() && masked.charAt(p + 1) == '-') {
                    while (p < masked.length() && masked.charAt(p) != '\n') p++;
                    continue;
                }
                int startLine = line, start = p;
                if (ch == '"') {
                    var value = new StringBuilder(); p++;
                    boolean closed = false;
                    while (p < masked.length()) {
                        char current = masked.charAt(p++);
                        if (current == '"') { closed = true; break; }
                        if (current == '\\' && p < masked.length() && masked.charAt(p) == '"') current = masked.charAt(p++);
                        if (current == '\n') line++;
                        value.append(current);
                    }
                    if (!closed) throw error(startLine, "Unclosed SFM string");
                    tokens.add(new SfmToken(value.toString(), true, startLine, start, p));
                } else if (",()!+<>=#".indexOf(ch) >= 0) {
                    String token = String.valueOf(ch); p++;
                    if ((ch == '<' || ch == '>') && p < masked.length() && masked.charAt(p) == '=') { token += '='; p++; }
                    tokens.add(new SfmToken(token, false, startLine, start, p));
                } else {
                    int begin = p;
                    while (p < masked.length() && !Character.isWhitespace(masked.charAt(p))
                            && ",()!+<>=#\"".indexOf(masked.charAt(p)) < 0
                            && !(masked.charAt(p) == '-' && p + 1 < masked.length() && masked.charAt(p + 1) == '-')) p++;
                    if (p == begin) throw error(line, "Unexpected SFM character");
                    tokens.add(new SfmToken(masked.substring(begin, p), false, startLine, begin, p));
                }
            }
        }

        List<Node> parse() {
            var root = new ArrayList<Node>();
            if (take("name")) {
                SfmToken token = next();
                if (!token.quoted) throw error(token.line, "SFM NAME requires a quoted name");
                if (token.text.isBlank() || token.text.length() > 128 || token.text.chars().anyMatch(Character::isISOControl))
                    throw error(token.line, "Factory name must contain 1 to 128 printable characters");
                var node = new SfmName(null, token.line);
                node.name = token.text;
                node.valueSpan = new Span(token.start + 1, token.end - 1);
                root.add(node);
            }
            var triggers = new ArrayList<Node>();
            while (cursor < tokens.size()) triggers.add(trigger());
            if (triggers.isEmpty()) throw error(1, "SFM program requires an EVERY trigger");
            root.addAll(triggers);
            return root;
        }

        boolean atEnd() { return cursor >= tokens.size(); }
        boolean peekIs(String word) { return !atEnd() && tokens.get(cursor).is(word); }
        SfmToken peek() {
            if (cursor >= tokens.size()) throw error(tokens.isEmpty() ? 1 : tokens.get(tokens.size() - 1).line, "Unexpected end of SFM code");
            return tokens.get(cursor);
        }
        SfmToken next() { SfmToken t = peek(); cursor++; return t; }
        boolean take(String word) { if (peekIs(word)) { cursor++; return true; } return false; }
        SfmToken require(String word) {
            SfmToken t = next();
            if (!t.is(word)) throw error(t.line, "Expected " + word.toUpperCase(Locale.ROOT));
            return t;
        }

        List<SfmToken> until(String keyword) {
            var result = new ArrayList<SfmToken>();
            while (cursor < tokens.size() && !tokens.get(cursor).is(keyword)) {
                SfmToken peek = peek();
                if (peek.is("end") || peek.is("every")) throw error(peek.line, "Expected " + keyword.toUpperCase(Locale.ROOT));
                result.add(next());
            }
            return result;
        }

        List<SfmToken> clause() {
            var result = new ArrayList<SfmToken>();
            int parentheses = 0;
            while (cursor < tokens.size()) {
                SfmToken token = peek();
                if (parentheses == 0 && !token.quoted && SFM_STARTS.contains(token.text.toLowerCase(Locale.ROOT))) break;
                if (token.is("(")) parentheses++;
                if (token.is(")") && --parentheses < 0) throw error(token.line, "Unexpected closing parenthesis");
                result.add(next());
            }
            if (parentheses != 0) {
                int line = result.isEmpty() ? peek().line : result.get(0).line;
                throw error(line, "Unclosed SFM parentheses");
            }
            return result;
        }

        String raw(SfmToken token) { return source.substring(token.start, token.end); }
        String slice(SfmToken first, SfmToken last) { return source.substring(first.start, last.end); }
        String joinedRaw(List<SfmToken> list) {
            var b = new StringBuilder();
            for (SfmToken t : list) { if (b.length() > 0) b.append(' '); b.append(raw(t)); }
            return b.toString();
        }
        Span span(List<SfmToken> list) { return list.isEmpty() ? null : new Span(list.get(0).start, list.get(list.size() - 1).end); }

        SfmTrigger trigger() {
            SfmToken begin = require("every");
            boolean pulse = take("redstone");
            var node = new SfmTrigger(null, begin.line);
            node.pulse = pulse;
            if (pulse) {
                require("pulse");
            } else {
                SfmToken peek = peek();
                boolean globalSuffix = false;
                if (peek.text.matches("[0-9]+[gG]?")) {
                    SfmToken number = next();
                    globalSuffix = number.text.endsWith("g") || number.text.endsWith("G");
                    node.global = globalSuffix;
                    String digits = globalSuffix ? number.text.substring(0, number.text.length() - 1) : number.text;
                    if (positiveLong(digits, number.line) < 1) throw error(number.line, "Interval must be positive");
                    node.intervalRaw = digits;
                    node.intervalSpan = new Span(number.start, number.end - (globalSuffix ? 1 : 0));
                }
                if (take("global") || take("g")) node.global = true;
                String ticksDigits = node.intervalRaw;
                String offsetDigits = null;
                if (take("plus") || take("+")) {
                    SfmToken offset = next();
                    parseNonnegative(offset.text, offset.line);
                    node.offsetRaw = offset.text; node.offsetSpan = new Span(offset.start, offset.end);
                    offsetDigits = offset.text;
                }
                SfmToken unit = next();
                if (unit.is("seconds") || unit.is("second")) {
                    node.unit = "seconds"; node.unitSpan = new Span(unit.start, unit.end);
                    try {
                        Math.multiplyExact(Long.parseLong(ticksDigits), 20L);
                        if (offsetDigits != null) Math.multiplyExact(Long.parseLong(offsetDigits), 20L);
                    } catch (ArithmeticException e) { throw error(unit.line, "SFM interval exceeds 64-bit ticks"); }
                } else if (unit.is("ticks") || unit.is("tick")) {
                    node.unit = "ticks"; node.unitSpan = new Span(unit.start, unit.end);
                } else throw error(unit.line, "Expected TICKS or SECONDS");
            }
            require("do");
            node.body = block(0);
            node.endLine = require("end").line;
            return node;
        }

        List<Node> block(int depth) {
            if (depth > 64) throw error(peek().line, "SFM blocks nest more than 64 levels");
            var result = new ArrayList<Node>();
            while (cursor < tokens.size() && !peekIs("end") && !peekIs("else")) {
                SfmToken token = next();
                if (token.is("if")) {
                    var node = new SfmIf(null, token.line);
                    List<SfmToken> condition = until("then"); require("then");
                    if (condition.isEmpty()) throw error(token.line, "Missing IF condition");
                    var branch = new SfmBranch();
                    branch.condition = joinedRaw(condition); branch.conditionSpan = span(condition); branch.body = block(depth + 1);
                    node.branches.add(branch);
                    while (peekIs("else")) {
                        SfmToken elseToken = next();
                        if (peekIs("if")) {
                            next();
                            List<SfmToken> other = until("then"); require("then");
                            if (other.isEmpty()) throw error(token.line, "Missing ELSE IF condition");
                            var extra = new SfmBranch();
                            extra.condition = joinedRaw(other); extra.conditionSpan = span(other); extra.body = block(depth + 1);
                            node.branches.add(extra);
                        } else { node.otherwiseLine = elseToken.line; node.otherwise = block(depth + 1); break; }
                    }
                    node.endLine = require("end").line;
                    result.add(node);
                } else if (token.is("forget")) {
                    List<SfmToken> labelTokens = clause();
                    var node = new SfmForget(null, token.line);
                    if (!labelTokens.isEmpty()) {
                        node.labels.addAll(labels(labelTokens, token.line));
                        SfmToken first = null, last = null;
                        for (SfmToken t : labelTokens) { if (t.is(",")) continue; if (first == null) first = t; last = t; }
                        if (first != null) node.labelsSpan = new Span(first.start, last.end);
                    }
                    result.add(node);
                } else if (token.is("input") || token.is("output")) {
                    boolean input = token.is("input");
                    String direction = input ? "from" : "to";
                    List<SfmToken> resources = until(direction); require(direction);
                    List<SfmToken> destinations = clause();
                    if (destinations.isEmpty()) throw error(token.line, "Missing SFM destination label");
                    result.add(route(token, input, resources, destinations));
                } else if (token.is("from") || token.is("to")) {
                    boolean input = token.is("from");
                    String action = input ? "input" : "output";
                    List<SfmToken> destinations = until(action); require(action);
                    if (destinations.isEmpty()) throw error(token.line, "Missing SFM destination label");
                    List<SfmToken> resources = clause();
                    result.add(route(token, input, resources, destinations));
                } else throw error(token.line, "Unknown SFM statement: " + token.text);
                ((SfmNode) result.getLast()).endLine = tokens.get(cursor - 1).line;
            }
            return result;
        }

        List<SfmLabel> labels(List<SfmToken> tokens, int line) {
            if (tokens.isEmpty()) throw error(line, "Missing SFM label");
            var result = new ArrayList<SfmLabel>();
            boolean expect = true;
            for (SfmToken token : tokens) {
                if (token.is(",")) {
                    if (expect) throw error(line, "Missing SFM label");
                    expect = true;
                } else {
                    if (!expect) throw error(line, "Unsupported SFM access clause: " + token.text);
                    var label = new SfmLabel(); label.text = token.text; label.span = new Span(token.start, token.end);
                    result.add(label); expect = false;
                }
            }
            return result;
        }

        String resource(List<SfmToken> tokens, int line) {
            if (tokens.isEmpty()) return "minecraft::item";
            var value = new StringBuilder();
            Set<String> forbidden = Set.of("retain", "each", "with", "without", "except", "or");
            for (SfmToken token : tokens) {
                if (!token.quoted && forbidden.contains(token.text.toLowerCase(Locale.ROOT)))
                    throw error(line, "Unsupported SFM resource clause: " + token.text);
                value.append(token.text);
            }
            String id = value.toString();
            if (id.equals("*")) id = "minecraft::item";
            else if (id.startsWith("item:")) id = "minecraft::item/" + id.substring(5);
            else if (id.startsWith("fluid:")) id = "minecraft::fluid/" + id.substring(6);
            else if (id.equals("fe::") || id.equals("forge_energy::")) id = "neoforge::fe";
            else if (id.endsWith("::")) throw error(line, "Unsupported SFM resource type: " + id);
            else if (!id.contains(":") && !id.startsWith("P") && !id.startsWith("O")) id = "minecraft:" + id;
            try { return FactorySelector.parse(id).canonical(); }
            catch (IllegalArgumentException e) { throw error(line, e.getMessage()); }
        }

        SfmRoute route(SfmToken token, boolean input, List<SfmToken> rawResources, List<SfmToken> rawDestinations) {
            var node = new SfmRoute(null, token.line);
            node.input = input;
            var access = new ArrayList<>(rawDestinations);
            if (access.size() >= 2 && access.get(access.size() - 1).is("side")) {
                String direction = access.get(access.size() - 2).text.toLowerCase(Locale.ROOT);
                switch (direction) {
                    case "top" -> node.side = "top";
                    case "bottom" -> node.side = "bottom";
                    case "north", "south", "east", "west" -> node.side = direction;
                    case "null" -> node.side = "";
                    default -> throw error(token.line, "Unsupported SFM side qualifier");
                }
                access.remove(access.size() - 1); access.remove(access.size() - 1);
            }
            node.destinations.addAll(labels(access, token.line));
            if (!access.isEmpty()) node.destinationsSpan = new Span(access.get(0).start, access.get(access.size() - 1).end);
            var resourceTokens = new ArrayList<>(rawResources);
            var exclusions = new ArrayList<SfmToken>();
            for (int i = 0; i < resourceTokens.size(); i++) {
                if (resourceTokens.get(i).is("except")) {
                    exclusions.addAll(resourceTokens.subList(i + 1, resourceTokens.size()));
                    resourceTokens = new ArrayList<>(resourceTokens.subList(0, i));
                    break;
                }
            }
            if (!exclusions.isEmpty()) {
                var values = new ArrayList<String>();
                int start = 0;
                for (int i = 0; i <= exclusions.size(); i++) {
                    if (i == exclusions.size() || exclusions.get(i).is(",")) {
                        if (start < i) {
                            var part = exclusions.subList(start, i);
                            values.add(resource(part, token.line));
                        } else if (i < exclusions.size()) throw error(token.line, "Missing SFM excluded resource");
                        start = i + 1;
                    }
                }
                node.exclusionsCanonical = String.join(",", values);
                node.exclusionsRaw = node.exclusionsCanonical;
                node.exclusionsSpan = new Span(exclusions.get(0).start, exclusions.get(exclusions.size() - 1).end);
            }
            int start = 0, depth = 0;
            for (int i = 0; i <= resourceTokens.size(); i++) {
                if (i < resourceTokens.size()) {
                    if (resourceTokens.get(i).is("(")) depth++;
                    if (resourceTokens.get(i).is(")")) depth--;
                }
                if (i == resourceTokens.size() || (depth == 0 && resourceTokens.get(i).is(","))) {
                    var clause = new ArrayList<>(resourceTokens.subList(start, i));
                    var c = new SfmClause();
                    if (!clause.isEmpty() && clause.get(0).is("must")) {
                        c.must = true; clause.remove(0);
                        if (clause.isEmpty() || !clause.get(0).text.matches("[0-9]+")) throw error(token.line, "must requires a positive quantity");
                    }
                    if (!clause.isEmpty() && clause.get(0).text.matches("[0-9]+")) {
                        SfmToken number = clause.remove(0);
                        long amount = parseNonnegative(number.text, token.line);
                        if (amount == 0) throw error(token.line, "SFM quantity must be positive");
                        c.amountRaw = Long.toString(amount); c.amountSpan = new Span(number.start, number.end);
                    }
                    c.baseCanonical = resource(clause, token.line);
                    if (!clause.isEmpty()) {
                        c.rawSelector = slice(clause.get(0), clause.get(clause.size() - 1));
                        c.selectorSpan = new Span(clause.get(0).start, clause.get(clause.size() - 1).end);
                    }
                    // Validate exclusions combined with this clause selector right away.
                    if (!node.exclusionsCanonical.isEmpty()) {
                        try { FactorySelector.parse(c.baseCanonical + "!(" + node.exclusionsCanonical + ")").canonical(); }
                        catch (IllegalArgumentException e) { throw error(token.line, e.getMessage()); }
                    }
                    node.clauses.add(c);
                    start = i + 1;
                }
            }
            return node;
        }
    }
}
