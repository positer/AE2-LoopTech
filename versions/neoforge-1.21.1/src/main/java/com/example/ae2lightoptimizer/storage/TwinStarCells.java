package com.example.ae2lightoptimizer.storage;

import appeng.api.stacks.AEKey;
import java.lang.reflect.Proxy;
import java.math.BigInteger;
import java.util.function.BiConsumer;

/** Optional TwinStar API. A view of the mounted inventory, never a second stock ledger. */
public final class TwinStarCells {
    private static final String API = "com.lumina.twinstar.api.";

    private TwinStarCells() {}

    public static void register() {
        try {
            Class<?> adapter = Class.forName(API + "StorageAdapter");
            Class<?> big = Class.forName(API + "IBigStorage");
            Object bridge = Proxy.newProxyInstance(adapter.getClassLoader(), new Class<?>[]{adapter},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "adapt" -> args[0] instanceof LoopStorageCellInventory cell && cell.supportsExact()
                                ? view(big, cell) : null;
                        case "equals" -> proxy == args[0];
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "toString" -> "LoopTech storage adapter";
                        default -> throw new UnsupportedOperationException(method.toString());
                    });
            Class.forName(API + "StorageAdapters").getMethod("register", adapter).invoke(null, bridge);
        } catch (ClassNotFoundException absent) {
            // TwinStar is optional.
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            com.mojang.logging.LogUtils.getLogger().warn("Cannot register TwinStar storage adapter", incompatible);
        }
    }

    @SuppressWarnings("unchecked")
    private static Object view(Class<?> api, LoopStorageCellInventory cell) {
        return Proxy.newProxyInstance(api.getClassLoader(), new Class<?>[]{api},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getAmount" -> cell.exactAmount((AEKey) args[0]);
                    case "isEndless" -> false;
                    case "insertBig", "extractBig" -> cell.transferBig((AEKey) args[0], (BigInteger) args[1],
                            (boolean) args[2], method.getName().equals("insertBig"));
                    case "forEachStored" -> {
                        cell.visitExact((BiConsumer<AEKey, BigInteger>) args[0]);
                        yield null;
                    }
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "LoopTech infinite cell";
                    default -> throw new UnsupportedOperationException(method.toString());
                });
    }
}
