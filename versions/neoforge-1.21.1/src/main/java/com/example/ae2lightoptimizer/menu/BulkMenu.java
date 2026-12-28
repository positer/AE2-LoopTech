package com.example.ae2lightoptimizer.menu;

/** Present on the AE2 amount menu only when no competing amount mixin owns the targets. */
public interface BulkMenu {
    void ae2lpt$requestBulk(String amount);
}
