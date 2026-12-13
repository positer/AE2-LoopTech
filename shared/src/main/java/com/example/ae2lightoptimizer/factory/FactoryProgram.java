package com.example.ae2lightoptimizer.factory;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Immutable, version-independent factory bytecode. Source line numbers survive compilation. */
public record FactoryProgram(String source, String name, Set<String> tags,
        List<Instruction> instructions, Map<String, Integer> functions, boolean recipe) {
    public FactoryProgram {
        tags = Set.copyOf(tags);
        instructions = List.copyOf(instructions);
        functions = Map.copyOf(functions);
    }

    /** Only single literal IDs are actionable. Wildcards, tags and addon types are open-ended. */
    public String saveStatus(java.util.function.Predicate<String> itemExists,
            java.util.function.Predicate<String> fluidExists) {
        for (var instruction : instructions) {
            boolean click = instruction.op() == Op.INTERACT;
            String id;
            if (click) id = instruction.interaction().item();
            else if (instruction.op() == Op.GET || instruction.op() == Op.PUT) {
                String argument = instruction.argument();
                int end = argument.indexOf((char) 31); // SFM routes use a unit separator.
                if (end < 0) end = argument.indexOf(' ');
                if (end <= 0) continue;
                id = argument.substring(0, end);
            } else continue;
            boolean itemOnly = click || id.startsWith("minecraft::item/");
            if (id.startsWith("minecraft::item/")) id = id.substring("minecraft::item/".length());
            if (!LITERAL_ID.matcher(id).matches()) continue;
            if (!itemExists.test(id) && (itemOnly || !fluidExists.test(id))) {
                return "Saved warning " + instruction.line() + " " + id;
            }
        }
        return "Saved";
    }

    private static final java.util.regex.Pattern LITERAL_ID =
            java.util.regex.Pattern.compile("[a-z0-9_.-]+:[a-z0-9_/.-]+");

    public enum Op { GET, PUT, TEST, JUMP, WAIT, REDSTONE, CALL, RETURN, DONE, TIMER, FORGET, COMPLETE, INTERACT }
    public record Instruction(Op op, String argument, int target, long amount, int line, boolean must,
            FactoryInteraction interaction) {
        public Instruction(Op op, String argument, int target, long amount, int line, boolean must) {
            this(op, argument, target, amount, line, must, null);
        }
        public Instruction(Op op, String argument, int target, long amount, int line) {
            this(op, argument, target, amount, line, false);
        }
    }

    public static final class CompileException extends IllegalArgumentException {
        private final int line;
        public CompileException(int line, String message) {
            super("Line " + line + ": " + message);
            this.line = line;
        }
        public int line() { return line; }
    }
}
