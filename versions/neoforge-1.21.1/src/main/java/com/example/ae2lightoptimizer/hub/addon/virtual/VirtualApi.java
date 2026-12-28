package com.example.ae2lightoptimizer.hub.addon.virtual;

import com.example.ae2lightoptimizer.hub.HubStructure;
import com.example.ae2lightoptimizer.hub.addon.virtual.HubVirtualStructures.Mount;
import com.example.ae2lightoptimizer.hub.addon.virtual.VirtualLayout.Kind;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Resolve the installed AE2VE layout once. No third-party types enter the mod's ABI. */
final class VirtualApi {
    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName("dev.ae2virtualexecutor." + name, false, VirtualApi.class.getClassLoader());
    }

    private static Field field(Class<?> type, String name) throws ReflectiveOperationException {
        var field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Method method(Class<?> type, String name, Class<?>... parameters) throws ReflectiveOperationException {
        var method = type.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        return method;
    }

    private final Class<?> stellar = type("content.DeviceEntity");
    private final Class<?> assembly = type("content.StellarPortEntity");
    private final Class<?> web = type("starweb.StarwebController");
    private final Class<?> celestial = type("starweb.StarwebT2ControllerEntity");
    private final Class<?> strip = type("stripping.StrippingHubEntity");
    private final Constructor<?> status = type("multiblock.StellarStructure$Status")
            .getConstructor(boolean.class, int.class, int.class, BlockPos.class, String.class);
    private final Method statusFormed = method(type("multiblock.StellarStructure$Status"), "formed");
    private final Field structure = field(stellar, "structureStatus");
    private final Field dirty = field(stellar, "structureDirty");
    private final Field inputs = field(stellar, "inputPorts");
    private final Field upgrades = field(stellar, "dimensionalModules");
    private final Field cores = field(stellar, "confluenceCores");
    private final Field auto = field(stellar, "autoBuilder");
    private final Method busy = method(type("multiblock.StellarAutoBuilder"), "busy");
    private final Method migrate = method(stellar, "migrateLegacyPatterns");
    private final Method refresh = method(assembly, "refreshPatterns");
    private final Field webJob = field(web, "job");
    private final Field webId = field(web, "owner");
    private final Field webScan = field(web, "scan");
    private final Field webMissing = field(web, "missing");
    private final Field webKey = field(web, "missingBlockKey");
    private final Field webFormed = field(web, "formed");
    private final Method webState = method(web, "setFormed", boolean.class);
    private final Field tables = field(celestial, "assemblies");
    private final Field modules = field(celestial, "ascensionModules");
    private final Field count = field(celestial, "assemblyCount");
    private final Field upgraded = field(celestial, "ascensionInstalled");
    private final Field stripJob = field(strip, "job");
    private final Field stripScan = field(strip, "scan");
    private final Field stripMissing = field(strip, "missing");
    private final Field stripPart = field(strip, "missingPart");
    private final Field stripFormed = field(strip, "formed");
    record StripReset(Field field, Object value) {}
    private final StripReset stripReset;
    private final boolean replacesTierOne;
    private final Field power = field(strip, "powerMode");
    private final List<Field> stellarOwnerFields = List.of(field(assembly, "ownerPos"),
            field(type("content.DimensionalModuleEntity"), "ownerPos"),
            field(type("content.ConfluenceCoreEntity"), "ownerPos"));
    private final List<Field> webOwnerFields = List.of(field(assembly, "starwebPos"),
            field(type("content.DimensionalModuleEntity"), "starwebPos"));

    VirtualApi() throws ReflectiveOperationException {
        // Fail closed if the full-scale validation entry points have changed.
        for (var host : List.of(web, strip)) method(host, "validate", ServerLevel.class);
        method(stellar, "checkStructure");
        method(stellar, "refreshPorts");
        method(strip, "hatches");
        method(strip, "activeModule", type("stripping.StrippingLayout$Part"));
        method(celestial, "envelopedTier1Pos");
        // In newer layouts the tier-two controller occupies the old controller's position.
        // Compare actual anchors instead of inferring a layout from a mod version string.
        var first = field(type("starweb.StarwebLayout"), "CONTROLLER").get(null);
        var second = field(type("starweb.StarwebT2Layout"), "CONTROLLER").get(null);
        replacesTierOne = first instanceof BlockPos && first.equals(second);
        stripReset = resolveStripReset(strip);
    }

    static StripReset resolveStripReset(Class<?> stripClass) throws ReflectiveOperationException {
        try {
            var progress = field(stripClass, "progress");
            if (progress.getType() == int.class) return new StripReset(progress, 0);
        } catch (NoSuchFieldException ledgerLayout) {
            // Newer native structures clear current power on disassembly while the run ledger
            // owns paid work and progression and must survive the loss of the shell.
            field(stripClass, "runLedger");
            try {
                var powerDraw = field(stripClass, "actualPower");
                if (powerDraw.getType() == long.class) return new StripReset(powerDraw, 0L);
            } catch (NoSuchFieldException paymentLayout) {
                var tickPower = field(stripClass, "tickPower");
                var noneField = field(tickPower.getType(), "NONE");
                Object none = noneField.get(null);
                if (none != null && tickPower.getType().isInstance(none)) {
                    return new StripReset(tickPower, none);
                }
            }
        }
        throw new NoSuchFieldException("Unsupported stripping state");
    }

    boolean replacesTierOne() { return replacesTierOne; }

    Object builder(BlockEntity host) {
        try { return auto.get(host); }
        catch (IllegalAccessException e) { throw new IllegalStateException(e); }
    }

    UUID owner(Kind kind, BlockEntity entity) {
        if (kind != Kind.WEB && kind != Kind.CELESTIAL) return null;
        try { return (UUID) webId.get(entity); }
        catch (IllegalAccessException e) { throw new IllegalStateException(e); }
    }

    boolean available(Kind kind, BlockEntity be, HubStructure hub) {
        try {
            if (kind == Kind.STELLAR) return stellar.isInstance(be) && !(boolean)busy.invoke(builder(be));
            if (kind == Kind.STRIP) return strip.isInstance(be) && stripJob.get(be) == null;
            if (kind == Kind.CELESTIAL || kind == Kind.WEB)
                return web.isInstance(be) && webJob.get(be) == null;
            // A loaded or unloaded active controller outside this shell keeps its previous bindings.
            for (Field field : stellarOwnerFields) {
                if (!field.getDeclaringClass().isInstance(be) || !(field.get(be) instanceof BlockPos pos) || hub.contains(pos)) continue;
                if (!(be.getLevel() instanceof ServerLevel level) || !level.hasChunkAt(pos)) return false;
                var ext = level.getBlockEntity(pos);
                if (stellar.isInstance(ext) && !ext.isRemoved()
                        && (((List<?>)inputs.get(ext)).contains(be)
                            || ((List<?>)upgrades.get(ext)).contains(be)
                            || ((List<?>)cores.get(ext)).contains(be)
                            || (boolean)statusFormed.invoke(structure.get(ext)))) return false;
            }
            for (Field field : webOwnerFields) {
                if (!field.getDeclaringClass().isInstance(be) || !(field.get(be) instanceof BlockPos pos) || hub.contains(pos)) continue;
                if (!(be.getLevel() instanceof ServerLevel level) || !level.hasChunkAt(pos)) return false;
                var ext = level.getBlockEntity(pos);
                if (celestial.isInstance(ext) && !ext.isRemoved()
                        && (((List<?>)tables.get(ext)).contains(be)
                            || ((List<?>)modules.get(ext)).contains(be)
                            || webFormed.getBoolean(ext))) return false;
            }
            return true;
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    @SuppressWarnings("unchecked")
    private static void fill(Field field, Mount mount, Kind role, boolean active) throws IllegalAccessException {
        var list = (List<BlockEntity>)field.get(mount.controller);
        list.clear();
        if (active) list.addAll(mount.get(role));
    }

    void apply(ServerLevel level, Mount m, boolean active, boolean unloading) {
        BlockEntity c = m.controller;
        boolean live = !unloading && !c.isRemoved() && level.hasChunkAt(c.getBlockPos()) && level.getBlockEntity(c.getBlockPos()) == c;
        try {
            switch (m.type) {
                case STELLAR -> {
                    fill(inputs, m, Kind.ASSEMBLY, active);
                    fill(upgrades, m, Kind.ASCENSION, active);
                    fill(cores, m, Kind.POWER, active);
                    int total = 1 + m.members.values().stream().mapToInt(List::size).sum();
                    structure.set(c, status.newInstance(active, active ? total : 0, total, null, ""));
                    dirty.setBoolean(c, !active);
                    if (live) {
                        m.paint(level, active);
                        if (active) migrate.invoke(c);
                    }
                }
                case STRIP -> {
                    stripScan.setInt(c, 0);
                    stripMissing.set(c, null);
                    stripPart.set(c, null);
                    stripFormed.setBoolean(c, active);
                    if (!active && !unloading) {
                        stripReset.field().set(c, stripReset.value());
                        power.setInt(c, 0);
                    }
                    if (!unloading) m.paint(level, active);
                }
                case WEB, CELESTIAL -> {
                    webScan.setInt(c, 0);
                    webMissing.set(c, null);
                    webKey.set(c, "");
                    if (m.type == Kind.CELESTIAL) {
                        fill(tables, m, Kind.ASSEMBLY, active);
                        fill(modules, m, Kind.ASCENSION, active);
                        count.setInt(c, active ? m.get(Kind.ASSEMBLY).size() : 0);
                        upgraded.setBoolean(c, active && !m.get(Kind.ASCENSION).isEmpty());
                    }
                    // Native tier transitions own link inheritance, domain effects, and ME processing.
                    if (live) {
                        webState.invoke(c, active);
                        if (m.type == Kind.CELESTIAL) {
                            var st = c.getBlockState();
                            level.sendBlockUpdated(c.getBlockPos(), st, st, 2);
                        }
                    } else webFormed.setBoolean(c, false);
                }
                default -> throw new IllegalArgumentException("Not a controller");
            }
            if (live) c.setChanged();
            if (!unloading) for (var port : m.get(Kind.ASSEMBLY)) {
                if (port.isRemoved() || !level.hasChunkAt(port.getBlockPos()) || level.getBlockEntity(port.getBlockPos()) != port) continue;
                refresh.invoke(port);
                var state = port.getBlockState();
                level.sendBlockUpdated(port.getBlockPos(), state, state, 2);
            }
        } catch (ReflectiveOperationException e) { throw new IllegalStateException("AE2VE attachment at " + c.getBlockPos(), e); }
    }
}
