package com.example.ae2lfprobe;

import appeng.menu.locator.MenuLocators;
import com.example.ae2lightoptimizer.factory.FactoryBlock;
import com.example.ae2lightoptimizer.factory.FactoryBlockEntity;
import com.example.ae2lightoptimizer.factory.FactoryCompiler;
import com.example.ae2lightoptimizer.factory.FactoryContent;
import com.example.ae2lightoptimizer.factory.FactoryEditorMenu;
import com.example.ae2lightoptimizer.factory.FactoryPatternData;
import com.example.ae2lightoptimizer.factory.FactoryPatternItem;
import com.example.ae2lightoptimizer.item.ModItems;
import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Window;
import java.awt.Rectangle;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap.Types;

public final class VisualEditorAudit {
   public static final String VISUAL_CLASS = "com.example.ae2lightoptimizer.client.FactoryVisualScreen";
   private static final String[] EDITOR_FIELD = new String[]{"editor"};
   private static final Pattern SIMPLE_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
   private static final String SEED_CODE = "# VisualEditorAudit 基线：注释、空行、行尾注释与末尾换行必须逐字保留\nimport Input,Buffer,Output,Ready\nname \"Visual QA\"\n\nfunc transfer\n    get must 1 minecraft:iron_ingot from Input # 行尾注释：铁锭\n    put minecraft:iron_ingot into Buffer\n\n    put minecraft:iron_ingot into Output\nend\nwhile Output has minecraft:iron_ingot > 0 and not (Buffer has #c:ingots > 0 or false) do\n    if Buffer has minecraft:iron_ingot < 128 do\n        transfer\n    else\n        wait 1 tick\n# 资源族与特殊选择器\nchannel\n    get must 1 #minecraft:planks from Input\n    get must 1 #c:ingots/netherite from Input\n    get must 1 #c:gems/emerald from Input\n    get must 1 #c:dusts/redstone from Input\n    get must 1 minecraft::item!(minecraft:gold_ingot) from Input\n    get must 1 minecraft:netherite_ingo? from Input\n    get must 1 #ae2lpt:nonexistent from Input\n    get must 1 #ae2lpt:missing_visual_tag from Input\n    get must 1 minecraft:water from Input\n    get must 1 minecraft::fluid/water from Input\n    get must 1 #c:ingots/netherite from Input\n    get must 1 minecraft:stone from Output\n    put minecraft:stone into Buffer\ndone\nwait 2 tick\n";
   private static Minecraft mc;
   private static Path reportDir;
   private static Path shotDir;
   private static boolean initialized;
   private static boolean finished;
   private static boolean passed;
   private static int globalTick;
   private static int worldWaitTicks;
   private static int warmupTicks;
   private static int taskIndex;
   private static int ensureCooldown;
   private static long startNanos;
   private static String startedAt = "";
   private static String finishedAt = "";
   private static String captureError = "";
   private static String apiSnapshotJson = "";
   private static BlockPos terminalPos;
   private static String lastEditedSource = "";
   private static int originalGuiScale = 0;
   private static int originalWindowW = -1;
   private static int originalWindowH = -1;
   private static String originalLanguageCode = "";
   private static boolean originalUiSaved;
   private static int scale1Width = -1;
   private static final Set<String> requestedShots = new LinkedHashSet<>();
   private static final List<Map<String, Object>> rows = new ArrayList<>();
   private static final List<String> failures = new ArrayList<>();
   private static final List<VisualEditorAudit.Task> tasks = new ArrayList<>();
   private static final Map<String, Object> meta = new LinkedHashMap<>();
   private static VisualEditorAudit.Task currentTask;

   private VisualEditorAudit() {
   }

   public static void tick(Minecraft client) {
      if (!finished) {
         mc = client;
         globalTick++;

         try {
            if (!initialized) {
               init();
            }

            if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) {
               if (++worldWaitTicks > 3600) {
                  failures.add("world/connection: singleplayer world did not become ready within 3600 ticks");
                  finishedAt = Instant.now().toString();
                  writeReport();
                  finished = true;
                  RestartState.exitRequested = true;
               } else if (worldWaitTicks % 20 == 0) {
                  writeReport();
               }

               return;
            }

            if (warmupTicks < 15) {
               warmupTicks++;
               return;
            }

            if (taskIndex >= tasks.size()) {
               finish(true);
               return;
            }

            VisualEditorAudit.Task task = tasks.get(taskIndex);
            if (task.age == 0) {
               currentTask = task;
               requestedShots.clear();
               captureError = "";
            }

            task.age++;

            VisualEditorAudit.Result result;
            try {
               result = task.tick(task.age);
            } catch (Throwable var4) {
               result = resultFromError(var4);
            }

            if (result == null) {
               if (task.age > task.timeoutTicks) {
                  result = VisualEditorAudit.Result.fail("timeout after " + task.age + " ticks at phase " + task.phase + "; " + task.note);
                  recordResult(task, result);
                  taskIndex++;
               } else if (globalTick % 20 == 0) {
                  writeReport();
               }

               return;
            }

            recordResult(task, result);
            taskIndex++;
         } catch (Throwable var5) {
            failures.add("internal: " + rootMessage(var5));
            meta.put("internalError", stackBrief(var5));
            finish(false);
         }
      }
   }

   private static void init() throws Exception {
      initialized = true;
      String dir = System.getProperty("ae2lf.probe.reportDir", "");
      if (dir.isEmpty()) {
         throw new IllegalStateException("ae2lf.probe.reportDir is required");
      } else {
         reportDir = Path.of(dir).toAbsolutePath();
         shotDir = reportDir.resolve("screenshots");
         Files.createDirectories(shotDir);
         startNanos = System.nanoTime();
         startedAt = Instant.now().toString();
         originalGuiScale = (Integer)mc.options.guiScale().get();
         originalWindowW = mc.getWindow().getScreenWidth();
         originalWindowH = mc.getWindow().getScreenHeight();
         originalLanguageCode = mc.options.languageCode;
         originalUiSaved = true;
         meta.put("generation", System.getProperty("ae2lf.probe.generation", "unspecified"));
         meta.put(
            "seedLengthUtf16",
            SEED_CODE
               .length()
         );
         meta.put(
            "seedSha256",
            sha256(
               SEED_CODE
            )
         );
         meta.put(
            "seedEndsWithNewline",
            SEED_CODE
               .endsWith("\n")
         );
         meta.put("mods", readMods());
         meta.put("modCount", ((List)meta.get("mods")).size());
         meta.put("initialWindow", windowInfo());
         meta.put("originalGuiScale", originalGuiScale);
         meta.put("originalLanguageCode", originalLanguageCode);
         tasks.add(new VisualEditorAudit.WorldTask());
         tasks.add(new VisualEditorAudit.OpenTerminalTask());
         tasks.add(new VisualEditorAudit.PrototypeUiShotTask());
         tasks.add(new QuickReferenceTask());
         tasks.add(new ControlLayoutTask());
         tasks.add(new QuickPaletteDragTask());
         tasks.add(new QuickGestureTask());
         tasks.add(new WorkspaceGestureTask());
         tasks.add(new OperandGestureTask());
         tasks.add(new QuickIngredientTask());
         tasks.add(
            new VisualEditorAudit.ToVisualTask("native-code-to-visual", "Right-click configuration button and open FactoryVisualScreen", "visual-opened")
         );
         tasks.add(new VisualEditorAudit.ReturnBaselineTask());
         tasks.add(
            new VisualEditorAudit.ToVisualTask(
               "reopen-visual-baseline", "Right-click configuration button again and verify visual source unchanged", "visual-reopened-baseline"
            )
         );
         tasks.add(new VisualEditorAudit.LocaleTask("locale-en-us", "en_us"));
         tasks.add(new VisualEditorAudit.LocaleTask("locale-zh-cn", "zh_cn"));
         tasks.add(new VisualEditorAudit.StructureShowcaseTask());
         tasks.add(new VisualEditorAudit.ExpressionZhShotTask());
         tasks.add(new VisualEditorAudit.GuiScaleTask(1));
         tasks.add(new VisualEditorAudit.GuiScaleTask(2));
         tasks.add(new VisualEditorAudit.SmallWindowTask());
         tasks.add(new VisualEditorAudit.SmallWindowJeiTask());
         tasks.add(new VisualEditorAudit.RefreshIndexTask());
         tasks.add(new VisualEditorAudit.DragTask("drop-reject-composite-selector", "composite"));
         tasks.add(new VisualEditorAudit.DragTask("drop-reject-device-label", "device"));
         tasks.add(new VisualEditorAudit.DragTask("drop-reject-fluid-ingredient", "fluid"));
         tasks.add(new VisualEditorAudit.DragTask("legal-drop-first-field", "legal1"));
         tasks.add(new VisualEditorAudit.UndoTask());
         tasks.add(new VisualEditorAudit.DragTask("legal-drop-second-field", "legal2"));
         tasks.add(new VisualEditorAudit.SaveReopenTask());
         tasks.add(new VisualEditorAudit.ReopenVisualAfterSaveTask());
         tasks.add(new VisualEditorAudit.ExpressionViewportTask());
         tasks.add(new VisualEditorAudit.ExpressionEditorTask());
         tasks.add(new VisualEditorAudit.PaletteDragShowcaseTask());
         tasks.add(new VisualEditorAudit.FamilyRotationTask());
         tasks.add(new VisualEditorAudit.HoverPauseTask());
         tasks.add(new VisualEditorAudit.FamilySingleTask());
         tasks.add(new VisualEditorAudit.FamilySpecialTask());
         tasks.add(new CondenserTitleTask());
         tasks.add(new VisualEditorAudit.CleanupTask());
         writeReport();
      }
   }

   private static void finish(boolean completed) {
      if (!finished) {
         finished = true;
         finishedAt = Instant.now().toString();
         passed = completed && failures.isEmpty() && rows.size() == tasks.size() && rows.stream().allMatch(row -> Boolean.TRUE.equals(row.get("passed")));

         try {
            writeReport();
         } catch (Throwable var2) {
            var2.printStackTrace();
         }

         RestartState.exitRequested = true;
      }
   }

   private static void writeReport() {
      if (reportDir != null) {
         try {
            Map<String, Object> report = new LinkedHashMap<>();
            report.put("schema", 1);
            report.put("kind", "ae2lpt-visual-editor-audit");
            report.put("status", finished ? "completed" : "running");
            report.put("passed", finished && passed);
            report.put("startedAt", startedAt);
            report.put("updatedAt", Instant.now().toString());
            report.put("finishedAt", finishedAt.isEmpty() ? null : finishedAt);
            report.put("failureReasons", new ArrayList<>(failures));
            report.put("reportDir", reportDir.toString());
            report.put("screenshotsDir", shotDir.toString());
            report.put("captureMethod", "net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget())");
            Map<String, Object> props = new LinkedHashMap<>();
            System.getProperties()
               .stringPropertyNames()
               .stream()
               .filter(k -> k.startsWith("ae2lf.probe."))
               .sorted()
               .forEach(k -> props.put(k, System.getProperty(k)));
            report.put("probeProperties", props);
            report.put("environment", meta);
            report.put("visualApiSnapshot", apiSnapshotJson);
            report.put("plannedSteps", tasks.stream().map(t -> t.id).toList());
            report.put("stepCount", rows.size());
            report.put("steps", new ArrayList<>(rows));
            Files.writeString(
               reportDir.resolve("visual-editor-report.json"),
               new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(report),
               StandardCharsets.UTF_8
            );
         } catch (Throwable var2) {
            var2.printStackTrace();
         }
      }
   }

   private static void recordResult(VisualEditorAudit.Task task, VisualEditorAudit.Result result) {
      List<String> relativeShots = new ArrayList<>();
      Map<String, Object> pngPixels = new LinkedHashMap<>();
      boolean shotsOk = !task.shots.isEmpty();
      String shotProblem = "";

      for (String name : task.shots) {
         Path file = shotDir.resolve(name + ".png");
         if (Files.isRegularFile(file) && file.toFile().length() != 0L) {
            try {
               int[] wh = pngSize(file);
               pngPixels.put(name, Map.of("width", wh[0], "height", wh[1], "bytes", Files.size(file)));
               relativeShots.add("screenshots/" + name + ".png");
            } catch (Throwable var10) {
               shotsOk = false;
               shotProblem = "invalid PNG " + file + ": " + rootMessage(var10);
            }
         } else {
            shotsOk = false;
            shotProblem = "missing actual screenshot " + file;
         }
      }

      if (!shotsOk && result.failure.isEmpty()) {
         result.failure = shotProblem.isEmpty() ? "no actual screenshot captured for step" : shotProblem;
      }

      if (!shotsOk) {
         result.passed = false;
      }

      if (!result.failure.isEmpty()) {
         result.passed = false;
      }

      Map<String, Object> row = new LinkedHashMap<>();
      row.put("id", task.id);
      row.put("operation", task.operation);
      row.put("assertions", result.assertions);
      row.put("actual", result.actual);
      row.put("tick", globalTick);
      row.put("durationTicks", task.age);
      row.put("screenshot", relativeShots.isEmpty() ? null : relativeShots.get(relativeShots.size() - 1));
      row.put("screenshots", relativeShots);
      row.put("pngPixels", pngPixels);
      row.put("passed", result.passed);
      row.put("failure", result.failure.isEmpty() ? null : result.failure);
      rows.add(row);
      if (!result.passed) {
         String reason = task.id + ": " + (result.failure.isEmpty() ? "assertion failed" : result.failure);
         failures.add(reason);
      }

      writeReport();
   }

   private static VisualEditorAudit.Result resultFromError(Throwable failure) {
      Throwable root = unwrap(failure);
      VisualEditorAudit.Result r = VisualEditorAudit.Result.fail(root.getClass().getSimpleName() + ": " + rootMessage(root));
      r.actual.put("exception", stackBrief(root));
      return r;
   }

   private static boolean snap(String name) {
      try {
         Path file = shotDir.resolve(name + ".png");
         if (Files.isRegularFile(file) && Files.size(file) > 0L) {
            return true;
         } else if (!captureError.isEmpty()) {
            throw new IllegalStateException(captureError);
         } else {
            if (currentTask != null) {
               currentTask.shots.add(name);
            }

            if (requestedShots.add(name)) {
               captureNow(name, file);
            }

            return Files.isRegularFile(file) && Files.size(file) > 0L;
         }
      } catch (Throwable var3) {
         throw var3 instanceof RuntimeException re ? re : new IllegalStateException(rootMessage(var3), var3);
      }
   }

   private static void captureNow(String name, Path file) {
      try {
         Files.createDirectories(file.getParent());
         Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
            try {
               NativeImage twrVar0$ = image;

               try {
                  image.writeToFile(file);
               } catch (Throwable var7) {
                  if (image != null) {
                     try {
                        twrVar0$.close();
                     } catch (Throwable var6) {
                        var7.addSuppressed(var6);
                     }
                  }

                  throw var7;
               }

               if (image != null) {
                  image.close();
               }
            } catch (Throwable var8) {
               captureError = "Screenshot.takeScreenshot callback failed for " + name + ": " + rootMessage(var8);
            }
         });
      } catch (Throwable var3) {
         captureError = "Screenshot.takeScreenshot failed for " + name + ": " + rootMessage(var3);
         throw new IllegalStateException(captureError, var3);
      }
   }

   private static int[] pngSize(Path file) throws Exception {
      int[] var6;
      try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
         byte[] signature = new byte[8];
         in.readFully(signature);
         if (signature[0] != -119 || signature[1] != 80 || signature[2] != 78 || signature[3] != 71) {
            throw new IllegalStateException("not a PNG: " + file);
         }

         in.readInt();
         byte[] type = new byte[4];
         in.readFully(type);
         int w = in.readInt();
         int h = in.readInt();
         var6 = new int[]{w, h};
      }

      return var6;
   }

   private static <T> CompletableFuture<T> runOnServer(Function<ServerPlayer, T> operation) {
      CompletableFuture<T> future = new CompletableFuture<>();

      try {
         mc.getSingleplayerServer().execute(() -> {
            try {
               List<ServerPlayer> players = mc.getSingleplayerServer().getPlayerList().getPlayers();
               if (players.isEmpty()) {
                  throw new IllegalStateException("integrated server has no player");
               }

               future.complete(operation.apply(players.getFirst()));
            } catch (Throwable var3x) {
               future.completeExceptionally(var3x);
            }
         });
      } catch (Throwable var3) {
         future.completeExceptionally(var3);
      }

      return future;
   }

   private static CompletableFuture<Void> runOnServer(Consumer<ServerPlayer> operation) {
      return runOnServer(p -> {
         operation.accept(p);
         return null;
      });
   }

   private static Method findMethod(Class<?> type, String name, Class<?>... params) {
      try {
         Method m = type.getMethod(name, params);
         m.setAccessible(true);
         return m;
      } catch (Throwable var6) {
         for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
               Method mx = c.getDeclaredMethod(name, params);
               mx.setAccessible(true);
               return mx;
            } catch (Throwable var5) {
            }
         }

         return null;
      }
   }

   private static Field findField(Class<?> type, String name) {
      for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
         try {
            Field f = c.getDeclaredField(name);
            f.setAccessible(true);
            return f;
         } catch (Throwable var4) {
         }
      }

      return null;
   }

   private static List<Field> allFields(Class<?> type) {
      List<Field> out = new ArrayList<>();

      for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
         for (Field f : c.getDeclaredFields()) {
            f.setAccessible(true);
            out.add(f);
         }
      }

      return out;
   }

   private static Object call(Object target, String name, Class<?>[] params, Object... args) throws Exception {
      if (target == null) {
         throw new IllegalStateException("cannot call " + name + " on null");
      } else {
         Method m = findMethod(target.getClass(), name, params);
         if (m == null) {
            throw new NoSuchMethodException(target.getClass().getName() + "." + name + paramTypes(params));
         } else {
            try {
               return m.invoke(target, args);
            } catch (InvocationTargetException var8) {
               Throwable cause = var8.getCause();
               if (cause instanceof Exception ex) {
                  throw ex;
               } else {
                  throw new RuntimeException(cause);
               }
            }
         }
      }
   }

   private static Object optionalCall(Object target, String... names) {
      if (target == null) {
         return null;
      } else {
         for (String name : names) {
            Method m = findMethod(target.getClass(), name);
            if (m != null && m.getParameterCount() == 0) {
               try {
                  Object value = m.invoke(target);
                  if (value instanceof Optional<?> opt) {
                     value = opt.orElse(null);
                  }

                  if (value != null) {
                     return value;
                  }
               } catch (Throwable var10) {
               }
            }
         }

         for (String namex : names) {
            Field f = findField(target.getClass(), namex);
            if (f != null) {
               try {
                  Object valuex = f.get(target);
                  if (valuex instanceof Optional<?> opt) {
                     valuex = opt.orElse(null);
                  }

                  if (valuex != null) {
                     return valuex;
                  }
               } catch (Throwable var9) {
               }
            }
         }

         return null;
      }
   }

   private static boolean hasMember(Object target, String... names) {
      if (target == null) {
         return false;
      } else {
         for (String name : names) {
            if (findMethod(target.getClass(), name) != null || findField(target.getClass(), name) != null) {
               return true;
            }
         }

         return false;
      }
   }

   private static String stringOf(Object value) {
      if (value == null) {
         return "";
      } else {
         return value instanceof Optional<?> opt ? stringOf(opt.orElse(null)) : String.valueOf(value);
      }
   }

   private static boolean boolOf(Object value) {
      if (value instanceof Boolean b) {
         return b;
      } else {
         return value instanceof Number n ? n.intValue() != 0 : Boolean.parseBoolean(String.valueOf(value));
      }
   }

   private static boolean nonEmpty(String value) {
      return value != null && !value.isEmpty();
   }

   private static String paramTypes(Class<?>[] params) {
      StringBuilder sb = new StringBuilder("(");

      for (int i = 0; i < params.length; i++) {
         if (i > 0) {
            sb.append(',');
         }

         sb.append(params[i].getSimpleName());
      }

      return sb.append(')').toString();
   }

   private static String sha256(String text) {
      try {
         byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
         StringBuilder sb = new StringBuilder();

         for (byte b : digest) {
            sb.append(String.format("%02x", b));
         }

         return sb.toString();
      } catch (Exception var7) {
         throw new RuntimeException(var7);
      }
   }

   private static String rootMessage(Throwable error) {
      Throwable t = unwrap(error);
      String message = t.getMessage();
      return message != null && !message.isBlank() ? message : t.toString();
   }

   private static Throwable unwrap(Throwable error) {
      Throwable t = error;

      while ((t instanceof InvocationTargetException || t instanceof CompletionException) && t.getCause() != null) {
         t = t.getCause();
      }

      return t;
   }

   private static String stackBrief(Throwable error) {
      Throwable t = unwrap(error);
      StringBuilder sb = new StringBuilder(t.toString());
      StackTraceElement[] st = t.getStackTrace();

      for (int i = 0; i < Math.min(8, st.length); i++) {
         sb.append("\n  at ").append(st[i]);
      }

      return sb.toString();
   }

   private static List<Map<String, Object>> readMods() {
      List<Map<String, Object>> mods = new ArrayList<>();

      try {
         Class<?> listClass = Class.forName("net.neoforged.fml.ModList");
         Object modList = listClass.getMethod("get").invoke(null);
         Object infos = modList.getClass().getMethod("getMods").invoke(modList);
         if (infos instanceof Collection) {
            for (Object info : (Collection)infos) {
               Map<String, Object> row = new LinkedHashMap<>();
               row.put("id", optionalCall(info, "getModId"));
               row.put("version", optionalCall(info, "getVersion"));
               row.put("name", optionalCall(info, "getDisplayName"));
               mods.add(row);
            }
         }
      } catch (Throwable var8) {
         Map<String, Object> error = new LinkedHashMap<>();
         error.put("error", rootMessage(var8));
         mods.add(error);
      }

      mods.sort((a, b) -> String.valueOf(a.get("id")).compareTo(String.valueOf(b.get("id"))));
      return mods;
   }

   private static Map<String, Object> windowInfo() {
      Map<String, Object> info = new LinkedHashMap<>();

      try {
         Window w = mc.getWindow();
         info.put("screenWidth", w.getScreenWidth());
         info.put("screenHeight", w.getScreenHeight());
         info.put("guiScaledWidth", w.getGuiScaledWidth());
         info.put("guiScaledHeight", w.getGuiScaledHeight());
         info.put("framebufferWidth", w.getWidth());
         info.put("framebufferHeight", w.getHeight());
      } catch (Throwable var2) {
         info.put("error", rootMessage(var2));
      }

      info.put("guiScaleOption", mc.options.guiScale().get());
      info.put("languageCode", mc.options.languageCode);
      if (mc.screen != null) {
         info.put("screenWidth", mc.screen.width);
         info.put("screenHeight", mc.screen.height);
         info.put("screen", mc.screen.getClass().getName());
      }

      return info;
   }

   private static boolean isVisualScreen(Object screen) {
      if (screen == null) {
         return false;
      } else if ("com.example.ae2lightoptimizer.client.FactoryVisualScreen".equals(screen.getClass().getName())) {
         return true;
      } else {
         try {
            if (apiVisualClass() != null && apiVisualClass().isInstance(screen)) {
               return true;
            }
         } catch (Throwable var2) {
         }

         return false;
      }
   }

   private static Class<?> apiVisualClass() {
      try {
         return Class.forName("com.example.ae2lightoptimizer.client.FactoryVisualScreen");
      } catch (Throwable var1) {
         return null;
      }
   }

   private static Object requireVisual() {
      if (!isVisualScreen(mc.screen)) {
         throw new IllegalStateException("FactoryVisualScreen is not active; current=" + (mc.screen == null ? "null" : mc.screen.getClass().getName()));
      } else {
         return mc.screen;
      }
   }

   private static String readVisualSource() throws Exception {
      Object screen = requireVisual();
      Object value = call(screen, "visualSource", new Class[0]);
      if (value instanceof String s) {
         return s;
      } else {
         throw new IllegalStateException("visualSource() did not return String: " + value);
      }
   }

   private static String readVisualStatus() {
      try {
         return stringOf(optionalCall(requireVisual(), "visualStatus"));
      } catch (Throwable var1) {
         return "";
      }
   }

   private static void resizeUi() {
      mc.resizeGui();
   }

   private static void sendUndoKey() {
      if (mc.screen != null) {
         mc.screen.keyPressed(new KeyEvent(90, 0, 2));
      }
   }

   private static String editorValue() throws Exception {
      if (mc.screen == null) {
         throw new IllegalStateException("no screen for editor value");
      } else {
         Object editor = null;

         for (String name : EDITOR_FIELD) {
            Field f = findField(mc.screen.getClass(), name);
            if (f != null) {
               editor = f.get(mc.screen);
               if (editor instanceof MultiLineEditBox) {
                  break;
               }
            }
         }

         if (editor instanceof MultiLineEditBox box) {
            return box.getValue();
         } else {
            throw new IllegalStateException("editor MultiLineEditBox not found on " + mc.screen.getClass().getName());
         }
      }
   }

   private static Map<String, Object> screenApiInfo(Object screen) {
      Map<String, Object> info = new LinkedHashMap<>();
      if (screen == null) {
         return info;
      } else {
         info.put("screenClass", screen.getClass().getName());
         List<String> methods = new ArrayList<>();

         for (Method m : screen.getClass().getMethods()) {
            if (m.getDeclaringClass() != Object.class) {
               methods.add(m.getName() + paramTypes(m.getParameterTypes()));
            }
         }

         Collections.sort(methods);
         info.put("publicMethods", methods);
         List<String> fields = new ArrayList<>();

         for (Field f : allFields(screen.getClass())) {
            if (!Modifier.isStatic(f.getModifiers())) {
               fields.add(f.getName() + ":" + f.getType().getSimpleName());
            }
         }

         info.put("fields", fields);
         return info;
      }
   }

   private static void refreshApiSnapshot() {
      try {
         Map<String, Object> info = screenApiInfo(requireVisual());
         List<?> rawSlots = (List<?>)call(requireVisual(), "resourceSlots", new Class[0]);
         List<Map<String, Object>> slotShapes = new ArrayList<>();

         for (int i = 0; i < Math.min(3, rawSlots.size()); i++) {
            Object raw = rawSlots.get(i);
            Map<String, Object> shape = new LinkedHashMap<>();
            shape.put("index", i);
            shape.put("class", raw == null ? "null" : raw.getClass().getName());
            if (raw != null) {
               List<String> methods = new ArrayList<>();

               for (Method m : raw.getClass().getMethods()) {
                  if (m.getDeclaringClass() != Object.class) {
                     methods.add(m.getName() + paramTypes(m.getParameterTypes()));
                  }
               }

               Collections.sort(methods);
               shape.put("methods", methods);
               shape.put("fields", allFields(raw.getClass()).stream().map(f -> f.getName() + ":" + f.getType().getSimpleName()).toList());
            }

            slotShapes.add(shape);
         }

         info.put("resourceSlotElements", slotShapes);
         apiSnapshotJson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(info);
      } catch (Throwable var11) {
         apiSnapshotJson = new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("apiSnapshotError", rootMessage(var11)));
      }
   }

   private static Map<String, Object> rectMap(Rect2i r) {
      if (r == null) {
         return null;
      } else {
         Map<String, Object> map = new LinkedHashMap<>();
         map.put("x", r.getX());
         map.put("y", r.getY());
         map.put("width", r.getWidth());
         map.put("height", r.getHeight());
         return map;
      }
   }

   private static VisualEditorAudit.State captureState() throws Exception {
      Object screen = requireVisual();
      VisualEditorAudit.State state = new VisualEditorAudit.State();
      state.source = readVisualSource();
      state.status = stringOf(optionalCall(screen, "visualStatus"));
      state.slots = readSlots(screen);
      state.stacks = screenStacks(screen);
      state.undo = readUndoState(screen);
      return state;
   }

   private static List<VisualEditorAudit.Slot> readSlots(Object screen) throws Exception {
      Object value = call(screen, "resourceSlots", new Class[0]);
      if (!(value instanceof List<?> list)) {
         throw new IllegalStateException("resourceSlots() did not return List<?>; got " + (value == null ? "null" : value.getClass().getName()));
      } else {
         ArrayList slots = new ArrayList();

         for (int i = 0; i < list.size(); i++) {
            VisualEditorAudit.Slot slot = extractSlot(list.get(i), i);
            slot.area = resolveSlotArea(screen, slot);
            slots.add(slot);
         }

         resolveRenderedItems(screen, slots);
         return slots;
      }
   }

   private static void resolveRenderedItems(Object screen, List<VisualEditorAudit.Slot> slots) {
      Object index = null;

      try {
         Field f = findField(screen.getClass(), "index");
         if (f != null) {
            index = f.get(screen);
         }
      } catch (Throwable var10) {
      }

      if (index != null) {
         Method stack = findMethod(index.getClass(), "stack", String.class);
         if (stack == null) {
            stack = findMethod(index.getClass(), "stackFor", String.class);
         }

         if (stack == null) {
            stack = findMethod(index.getClass(), "getStack", String.class);
         }

         if (stack != null) {
            for (VisualEditorAudit.Slot s : slots) {
               if (nonEmpty(s.renderedItemId)) {
                  s.stackAccessorPresent = true;
               } else {
                  String candidate = nonEmpty(s.currentMember) ? s.currentMember : (s.familyMembers.size() == 1 ? s.familyMembers.get(0) : null);
                  if (!nonEmpty(candidate) && s.acceptsItemDrop && nonEmpty(s.selector)) {
                     candidate = s.selector;
                  }

                  if (nonEmpty(candidate)) {
                     try {
                        Object st = stack.invoke(index, candidate);
                        String id = extractStackId(st);
                        s.stackAccessorPresent = true;
                        if (nonEmpty(id)) {
                           s.renderedItemId = id;
                           s.rawState.put("renderedVia", "FactoryVisualScreen.index.stack(" + candidate + ") = " + id);
                        }
                     } catch (Throwable var9) {
                     }
                  }
               }
            }
         }
      }
   }

   private static VisualEditorAudit.Slot extractSlot(Object raw, int index) {
      VisualEditorAudit.Slot slot = new VisualEditorAudit.Slot();
      slot.raw = raw;
      slot.index = index;
      if (raw == null) {
         slot.key = "slot#" + index;
         return slot;
      } else {
         slot.key = stringOf(optionalCall(raw, "key", "slotKey", "id", "fieldKey", "resourceKey"));
         slot.nodeId = stringOf(optionalCall(raw, "nodeId", "blockId", "node"));
         slot.path = stringOf(optionalCall(raw, "path", "fieldPath", "field"));
         slot.selector = stringOf(optionalCall(raw, "selector", "expression", "sourceText", "resource", "resourceId", "text", "value", "displayText"));
         if (slot.selector.isEmpty()) {
            slot.selector = stringOf(optionalCall(raw, "display", "label", "name"));
         }

         if (slot.key.isEmpty()) {
            slot.key = nonEmpty(slot.selector) ? slot.selector : "slot#" + index;
         }

         Object accepts = optionalCall(raw, "acceptsItemDrop", "acceptsDrop", "acceptsItem", "acceptsExternalDrop", "droppable", "editable", "dropTarget");
         slot.acceptsItemDrop = accepts != null && boolOf(accepts);
         Object family = optionalCall(raw, "familyMembers", "members", "candidates", "choices", "family", "memberIds", "familyIds");
         slot.familyMembers = stringList(family);
         slot.currentMember = stringOf(
            optionalCall(
               raw, "currentFamilyMember", "currentMember", "activeMember", "current", "currentId", "displayedMember", "shownMember", "currentFamilyId"
            )
         );
         if (slot.currentMember.isEmpty()) {
            Object current = optionalCall(raw, "currentFamilyMember", "currentMember", "activeMember", "current", "currentId", "displayedMember");
            if (current != null && !(current instanceof Number)) {
               slot.currentMember = stringOf(current);
            } else if (optionalCall(raw, "currentFamilyIndex", "currentMemberIndex", "memberIndex", "familyIndex") instanceof Number n
               && n.intValue() >= 0
               && n.intValue() < slot.familyMembers.size()) {
               slot.currentMember = slot.familyMembers.get(n.intValue());
            }
         }

         String[] stackNames = new String[]{
            "itemStack", "renderedStack", "stack", "iconStack", "previewStack", "currentStack", "displayStack", "icon", "item", "modelStack"
         };
         slot.stackAccessorPresent = hasMember(raw, stackNames);
         slot.renderedItemId = extractStackId(optionalCall(raw, stackNames));

         for (String name : List.of(
            "kind",
            "type",
            "category",
            "role",
            "label",
            "title",
            "status",
            "reason",
            "state",
            "mode",
            "sourceLine",
            "line",
            "occurrences",
            "count",
            "index",
            "slotRole",
            "protected",
            "editable",
            "familyKind",
            "iconItemId",
            "displayName",
            "familyName"
         )) {
            Object v = optionalCall(raw, name);
            if (v != null && isScalarLike(v)) {
               slot.rawState.put(name, describeScalar(v));
            }
         }

         return slot;
      }
   }

   private static boolean isScalarLike(Object value) {
      return value instanceof CharSequence
         || value instanceof Number
         || value instanceof Boolean
         || value instanceof Enum
         || value instanceof Collection
         || value instanceof Map
         || value instanceof ItemStack;
   }

   private static Object describeScalar(Object value) {
      if (value == null) {
         return null;
      } else if (value instanceof CharSequence || value instanceof Number || value instanceof Boolean) {
         return value;
      } else if (value instanceof Enum<?> e) {
         return e.name();
      } else if (value instanceof ItemStack stack) {
         return stack.isEmpty() ? "empty" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
      } else if (value instanceof Collection<?> c) {
         return c.stream().map(VisualEditorAudit::describeScalar).toList();
      } else if (value instanceof Map<?, ?> m) {
         Map<String, Object> out = new LinkedHashMap<>();
         m.forEach((k, v) -> out.put(String.valueOf(k), describeScalar(v)));
         return out;
      } else {
         String s = String.valueOf(value);
         return s.length() > 200 ? s.substring(0, 200) + "..." : s;
      }
   }

   private static List<String> stringList(Object value) {
      if (value == null) {
         return List.of();
      } else if (value instanceof Optional<?> opt) {
         return stringList(opt.orElse(null));
      } else if (value instanceof CharSequence s) {
         String text = s.toString().trim();
         return text.isEmpty() ? List.of() : List.of(text.split("\\s*,\\s*"));
      } else {
         List<String> out = new ArrayList<>();
         if (value instanceof Collection) {
            for (Object e : (Collection)value) {
               String s = stringOf(e);
               if (!s.isEmpty()) {
                  out.add(s);
               }
            }
         } else if (value.getClass().isArray()) {
            for (int i = 0; i < Array.getLength(value); i++) {
               String s = stringOf(Array.get(value, i));
               if (!s.isEmpty()) {
                  out.add(s);
               }
            }
         } else if (value instanceof Map<?, ?> m) {
            for (Object ex : m.values()) {
               String s = stringOf(ex);
               if (!s.isEmpty()) {
                  out.add(s);
               }
            }
         } else {
            String s = stringOf(value);
            if (!s.isEmpty()) {
               out.add(s);
            }
         }

         return out;
      }
   }

   private static String extractStackId(Object value) {
      if (value == null) {
         return null;
      } else if (value instanceof Optional<?> opt) {
         return extractStackId(opt.orElse(null));
      } else if (value instanceof ItemStack stack) {
         return stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
      } else if (value instanceof Collection) {
         for (Object e : (Collection)value) {
            String id = extractStackId(e);
            if (nonEmpty(id)) {
               return id;
            }
         }

         return null;
      } else if (value instanceof Map<?, ?> m) {
         for (Object ex : m.values()) {
            String id = extractStackId(ex);
            if (nonEmpty(id)) {
               return id;
            }
         }

         return null;
      } else {
         if (value.getClass().getName().startsWith("com.example.")) {
            for (Field f : allFields(value.getClass())) {
               if (ItemStack.class.isAssignableFrom(f.getType())) {
                  try {
                     return extractStackId(f.get(value));
                  } catch (Throwable var5) {
                  }
               }
            }
         }

         return null;
      }
   }

   private static Map<String, Object> screenStacks(Object screen) {
      Map<String, Object> out = new LinkedHashMap<>();
      if (screen == null) {
         return out;
      } else {
         for (Field f : allFields(screen.getClass())) {
            if (!Modifier.isStatic(f.getModifiers())) {
               String lower = f.getName().toLowerCase();
               if (lower.contains("stack") || lower.contains("icon") || lower.contains("render") || lower.contains("preview") || lower.contains("model")) {
                  try {
                     Object v = f.get(screen);
                     if (v != null) {
                        Object d = stackEvidence(v);
                        if (d != null) {
                           out.put(f.getName(), d);
                        }
                     }
                  } catch (Throwable var8) {
                  }
               }
            }
         }

         for (String name : List.of("renderedItemStacks", "visualItemStacks", "previewStacks", "renderedStacks")) {
            try {
               Object v = optionalCall(screen, name);
               Object d = stackEvidence(v);
               if (d != null) {
                  out.put("method:" + name, d);
               }
            } catch (Throwable var7) {
            }
         }

         return out;
      }
   }

   private static Object stackEvidence(Object value) {
      if (value == null) {
         return null;
      } else if (value instanceof ItemStack stack) {
         return stack.isEmpty() ? "empty" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
      } else if (value instanceof Optional<?> opt) {
         return stackEvidence(opt.orElse(null));
      } else if (value instanceof Collection<?> c) {
         List<Object> list = new ArrayList<>();

         for (Object e : c) {
            Object d = stackEvidence(e);
            if (d != null) {
               list.add(d);
            }
         }

         return list.isEmpty() ? null : list;
      } else if (value instanceof Map<?, ?> m) {
         Map<String, Object> map = new LinkedHashMap<>();

         for (Entry<?, ?> ex : m.entrySet()) {
            Object d = stackEvidence(ex.getValue());
            if (d != null) {
               map.put(String.valueOf(ex.getKey()), d);
            }
         }

         return map.isEmpty() ? null : map;
      } else {
         return null;
      }
   }

   private static Rect2i rectOf(Object value) {
      if (value == null) {
         return null;
      } else if (value instanceof Rect2i r) {
         return new Rect2i(r.getX(), r.getY(), r.getWidth(), r.getHeight());
      } else if (value instanceof Optional<?> opt) {
         return rectOf(opt.orElse(null));
      } else if (value instanceof int[] a && a.length == 4) {
         return new Rect2i(a[0], a[1], a[2], a[3]);
      } else if (value instanceof Rectangle r) {
         return new Rect2i(r.x, r.y, r.width, r.height);
      } else {
         Integer x = intMember(value, "x", "getX", "left", "minX");
         Integer y = intMember(value, "y", "getY", "top", "minY");
         Integer w = intMember(value, "width", "getWidth", "w");
         Integer h = intMember(value, "height", "getHeight", "h");
         if (x == null || y == null || w == null || h == null) {
            Integer right = intMember(value, "right", "maxX", "getRight");
            Integer bottom = intMember(value, "bottom", "maxY", "getBottom");
            if (x != null && y != null && right != null && bottom != null) {
               w = right - x;
               h = bottom - y;
            }
         }

         return x != null && y != null && w != null && h != null ? new Rect2i(x, y, w, h) : null;
      }
   }

   private static Integer intMember(Object target, String... names) {
      return optionalCall(target, names) instanceof Number n ? n.intValue() : null;
   }

   private static Map<String, Object> parseRectOverrides(String raw) {
      Map<String, Object> map = new LinkedHashMap<>();
      if (raw != null && !raw.isBlank()) {
         for (String part : raw.split(";")) {
            int eq = part.indexOf(61);
            if (eq > 0) {
               String key = part.substring(0, eq).trim();
               String[] xywh = part.substring(eq + 1).trim().split(",");
               if (xywh.length == 4) {
                  try {
                     map.put(
                        key,
                        new Rect2i(
                           Integer.parseInt(xywh[0].trim()),
                           Integer.parseInt(xywh[1].trim()),
                           Integer.parseInt(xywh[2].trim()),
                           Integer.parseInt(xywh[3].trim())
                        )
                     );
                  } catch (NumberFormatException var10) {
                  }
               }
            }
         }

         return map;
      } else {
         return map;
      }
   }

   private static Rect2i overrideRect(VisualEditorAudit.Slot slot, boolean allowSelector) {
      Map<String, Object> overrides = parseRectOverrides(System.getProperty("ae2lf.probe.visualSlotAreas", ""));
      if (overrides.containsKey(slot.key)) {
         return (Rect2i)overrides.get(slot.key);
      } else if (allowSelector && overrides.containsKey(slot.selector)) {
         return (Rect2i)overrides.get(slot.selector);
      } else {
         String direct = System.getProperty("ae2lf.probe.visualSlotArea." + slot.key, "");
         return !direct.isBlank() ? rectOf(direct.split(",")) : null;
      }
   }

   private static Rect2i resolveSlotArea(Object screen, VisualEditorAudit.Slot slot) {
      for (String name : List.of("visibleDropArea", "dropAreaForSlot")) {
         Method m = findMethod(screen.getClass(), name, String.class);
         if (m != null) {
            try {
               Object v = m.invoke(screen, slot.key);
               Rect2i r = rectOf(v);
               return r != null && r.getWidth() > 0 && r.getHeight() > 0 ? r : new Rect2i(0, 0, 0, 0);
            } catch (Throwable var12) {
            }
         }
      }

      if (slot.raw != null) {
         Rect2i fromRaw = rectOf(
            optionalCall(
               slot.raw,
               "visibleArea",
               "clippedArea",
               "visibleRect",
               "dropArea",
               "area",
               "bounds",
               "rect",
               "dropBounds",
               "screenArea",
               "screenBounds",
               "viewport",
               "hitArea",
               "box",
               "region"
            )
         );
         if (fromRaw != null) {
            return fromRaw;
         }
      }

      Rect2i override = overrideRect(slot, true);
      if (override != null) {
         return override;
      } else {
         for (String namex : List.of(
            "slotArea",
            "resourceArea",
            "slotBounds",
            "resourceBounds",
            "dropArea",
            "dropBounds",
            "resourceDropArea",
            "slotRect",
            "slotScreenArea",
            "getSlotArea",
            "getSlotBounds",
            "getResourceArea",
            "getResourceDropArea",
            "getSlotRect",
            "getSlotScreenArea",
            "areaFor",
            "boundsFor"
         )) {
            Method m = findMethod(screen.getClass(), namex, String.class);
            if (m != null) {
               for (String arg : List.of(slot.key, slot.selector)) {
                  try {
                     Rect2i r = rectOf(m.invoke(screen, arg));
                     if (r != null) {
                        return r;
                     }
                  } catch (Throwable var11) {
                  }
               }
            }
         }

         for (String namexx : List.of("slotAreas", "resourceAreas", "dropAreas", "slotBounds", "resourceBounds", "getSlotAreas", "getResourceAreas")) {
            Method m = findMethod(screen.getClass(), namexx);
            if (m != null) {
               try {
                  Object v = m.invoke(screen);
                  Rect2i r = areaFromCollection(v, slot);
                  if (r != null) {
                     return r;
                  }
               } catch (Throwable var10) {
               }
            }
         }

         for (Field f : allFields(screen.getClass())) {
            if (!Modifier.isStatic(f.getModifiers())) {
               String lower = f.getName().toLowerCase();
               if ((lower.contains("slot") || lower.contains("resource") || lower.contains("drop"))
                  && (lower.contains("area") || lower.contains("bound") || lower.contains("rect"))) {
                  try {
                     Rect2i r = areaFromCollection(f.get(screen), slot);
                     if (r != null) {
                        return r;
                     }
                  } catch (Throwable var9) {
                  }
               }
            }
         }

         return null;
      }
   }

   private static Rect2i areaFromCollection(Object value, VisualEditorAudit.Slot slot) {
      if (value == null) {
         return null;
      } else if (value instanceof Map<?, ?> m) {
         for (String k : List.of(slot.key, slot.selector)) {
            if (m.containsKey(k)) {
               Rect2i r = rectOf(m.get(k));
               if (r != null) {
                  return r;
               }
            }
         }

         return null;
      } else if (value instanceof List<?> list) {
         return slot.index >= 0 && slot.index < list.size() ? rectOf(list.get(slot.index)) : null;
      } else if (value.getClass().isArray()) {
         Object elem = slot.index < Array.getLength(value) ? Array.get(value, slot.index) : null;
         return rectOf(elem);
      } else {
         return rectOf(value);
      }
   }

   private static Rect2i previewArea(Object screen, VisualEditorAudit.Slot slot) {
      if (slot.raw != null) {
         Rect2i raw = rectOf(optionalCall(slot.raw, "previewArea", "familyPreviewArea", "previewBounds", "previewRect", "familyArea"));
         if (raw != null) {
            return raw;
         }
      }

      for (String name : List.of(
         "previewArea", "familyPreviewArea", "getPreviewArea", "getFamilyPreviewArea", "previewBounds", "familyArea", "getFamilyArea", "previewRect"
      )) {
         Method m = findMethod(screen.getClass(), name);
         if (m != null && m.getParameterCount() == 0) {
            try {
               Rect2i r = rectOf(m.invoke(screen));
               if (r != null) {
                  return r;
               }
            } catch (Throwable var7) {
            }
         }
      }

      for (Field f : allFields(screen.getClass())) {
         if (!Modifier.isStatic(f.getModifiers())) {
            String lower = f.getName().toLowerCase();
            if ((lower.contains("preview") || lower.contains("family")) && (lower.contains("area") || lower.contains("bound") || lower.contains("rect"))) {
               try {
                  Rect2i r = rectOf(f.get(screen));
                  if (r != null) {
                     return r;
                  }
               } catch (Throwable var6) {
               }
            }
         }
      }

      String prop = System.getProperty("ae2lf.probe.visualPreviewArea", "");
      if (!prop.isBlank()) {
         String[] xywh = prop.split(",");
         if (xywh.length == 4) {
            try {
               return new Rect2i(
                  Integer.parseInt(xywh[0].trim()), Integer.parseInt(xywh[1].trim()), Integer.parseInt(xywh[2].trim()), Integer.parseInt(xywh[3].trim())
               );
            } catch (NumberFormatException var8) {
            }
         }
      }

      return slot.area;
   }

   private static boolean slotChanged(VisualEditorAudit.Slot a, VisualEditorAudit.Slot b) {
      return !a.selector.equals(b.selector)
         || !a.currentMember.equals(b.currentMember)
         || !a.familyMembers.equals(b.familyMembers)
         || a.acceptsItemDrop != b.acceptsItemDrop
         || !String.valueOf(a.renderedItemId).equals(String.valueOf(b.renderedItemId));
   }

   private static Map<String, Object> stableSlotMap(VisualEditorAudit.Slot s) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("key", s.key);
      m.put("selector", s.selector);
      m.put("acceptsItemDrop", s.acceptsItemDrop);
      m.put("familyMembers", s.familyMembers);
      m.put("status", s.rawState.get("status"));
      return m;
   }

   private static List<Map<String, Object>> stableSlotFingerprints(List<VisualEditorAudit.Slot> slots) {
      List<Map<String, Object>> out = new ArrayList<>();

      for (VisualEditorAudit.Slot s : slots) {
         out.add(stableSlotMap(s));
      }

      return out;
   }

   private static List<Map<String, Object>> stableSlotFingerprintsExcept(List<VisualEditorAudit.Slot> slots, int exceptIndex) {
      List<Map<String, Object>> out = new ArrayList<>();

      for (VisualEditorAudit.Slot s : slots) {
         if (s.index != exceptIndex) {
            out.add(stableSlotMap(s));
         }
      }

      return out;
   }

   private static List<String> changedStableKeys(List<VisualEditorAudit.Slot> before, List<VisualEditorAudit.Slot> after) {
      List<String> out = new ArrayList<>();
      int n = Math.max(before.size(), after.size());

      for (int i = 0; i < n; i++) {
         VisualEditorAudit.Slot a = i < before.size() ? before.get(i) : null;
         VisualEditorAudit.Slot b = i < after.size() ? after.get(i) : null;
         if (a == null || b == null || !stableSlotMap(a).equals(stableSlotMap(b))) {
            out.add((a != null ? a.key : b.key) + "#" + i);
         }
      }

      return out;
   }

   private static List<Map<String, Object>> slotFingerprints(List<VisualEditorAudit.Slot> slots) {
      return slots.stream().map(s -> {
         Map<String, Object> m = s.toMap(false);
         m.remove("index");
         m.remove("raw");
         return m;
      }).toList();
   }

   private static VisualEditorAudit.Slot findSlotByKey(List<VisualEditorAudit.Slot> slots, String key) {
      for (VisualEditorAudit.Slot s : slots) {
         if (s.key.equals(key)) {
            return s;
         }
      }

      return null;
   }

   private static String slotForToken(List<VisualEditorAudit.Slot> slots, String token) {
      String needle = token.toLowerCase();

      for (VisualEditorAudit.Slot s : slots) {
         if (s.selector.toLowerCase().contains(needle)) {
            return s.key;
         }
      }

      return null;
   }

   private static Map<String, Object> readUndoState(Object screen) {
      Map<String, Object> out = new LinkedHashMap<>();
      if (screen == null) {
         return out;
      } else {
         for (Field f : allFields(screen.getClass())) {
            if (!Modifier.isStatic(f.getModifiers())) {
               String lower = f.getName().toLowerCase();
               if (lower.contains("undo") || lower.contains("redo") || lower.contains("history")) {
                  try {
                     Object v = f.get(screen);
                     if (v == null) {
                        out.put(f.getName(), null);
                     } else if (v instanceof Collection<?> c) {
                        out.put(f.getName(), c.size());
                     } else if (v instanceof Map<?, ?> m) {
                        out.put(f.getName(), m.size());
                     } else if (v.getClass().isArray()) {
                        out.put(f.getName(), Array.getLength(v));
                     } else if (v instanceof Number || v instanceof Boolean || v instanceof CharSequence) {
                        out.put(f.getName(), v);
                     }
                  } catch (Throwable var9) {
                  }
               }
            }
         }

         for (String name : List.of(
            "undoDepth",
            "undoSize",
            "getUndoDepth",
            "getUndoSize",
            "canUndo",
            "hasUndo",
            "undoAvailable",
            "undoCount",
            "visualCanUndo",
            "visualCanRedo",
            "visualCanUndoDepth",
            "visualCanRedoDepth"
         )) {
            Method m = findMethod(screen.getClass(), name);
            if (m != null && m.getParameterCount() == 0) {
               try {
                  out.put("method:" + name, m.invoke(screen));
               } catch (Throwable var8) {
               }
            }
         }

         return out;
      }
   }

   private static int[] singleSpan(String before, String after) {
      int max = Math.min(before.length(), after.length());
      int prefix = 0;

      while (prefix < max && before.charAt(prefix) == after.charAt(prefix)) {
         prefix++;
      }

      int suffix = 0;

      while (
         suffix < Math.min(before.length() - prefix, after.length() - prefix)
            && before.charAt(before.length() - 1 - suffix) == after.charAt(after.length() - 1 - suffix)
      ) {
         suffix++;
      }

      return new int[]{prefix, before.length() - suffix, after.length() - suffix};
   }

   private static Map<String, Object> diffMap(String before, String after) {
      int[] span = singleSpan(before, after);
      Map<String, Object> map = new LinkedHashMap<>();
      map.put("commonPrefixChars", span[0]);
      map.put("commonSuffixChars", Math.min(before.length() - span[1], after.length() - span[2]));
      map.put("removed", before.substring(span[0], span[1]));
      map.put("inserted", after.substring(span[0], span[2]));
      map.put("removedStart", span[0]);
      map.put("removedEnd", span[1]);
      map.put("insertedEnd", span[2]);
      map.put("changed", !before.equals(after));
      return map;
   }

   private static String findRenderedStackForSlot(VisualEditorAudit.State state, VisualEditorAudit.Slot target) {
      if (target == null) {
         return null;
      } else if (nonEmpty(target.renderedItemId)) {
         return target.renderedItemId;
      } else {
         return lookupStack(state.stacks, target.key, target.selector) instanceof String s ? s : null;
      }
   }

   private static Object lookupStack(Object node, String key, String selector) {
      if (node == null) {
         return null;
      } else if (node instanceof String s) {
         return s;
      } else if (node instanceof List) {
         for (Object e : (List)node) {
            Object f = lookupStack(e, key, selector);
            if (f != null) {
               return f;
            }
         }

         return null;
      } else {
         if (node instanceof Map<?, ?> m) {
            for (Entry<?, ?> ex : m.entrySet()) {
               String k = String.valueOf(ex.getKey());
               if (k.equals(key) || k.equals(selector) || k.contains(key) || nonEmpty(selector) && k.contains(selector)) {
                  Object f = lookupStack(ex.getValue(), key, selector);
                  if (f != null) {
                     return f;
                  }
               }
            }

            for (Object v : m.values()) {
               Object f = lookupStack(v, key, selector);
               if (f != null) {
                  return f;
               }
            }
         }

         return null;
      }
   }

   private static List<VisualEditorAudit.WidgetInfo> collectWidgets() {
      List<VisualEditorAudit.WidgetInfo> out = new ArrayList<>();
      if (mc.screen == null) {
         return out;
      } else {
         Map<AbstractWidget, VisualEditorAudit.WidgetInfo> seen = new LinkedHashMap<>();

         try {
            for (GuiEventListener child : mc.screen.children()) {
               if (child instanceof AbstractWidget widget) {
                  addWidget(seen, widget, "", "children");
               }
            }
         } catch (Throwable var12) {
         }

         Iterator var13 = allFields(mc.screen.getClass()).iterator();

         while (true) {
            Field f;
            Object v;
            while (true) {
               if (!var13.hasNext()) {
                  out.addAll(seen.values());
                  if (isVisualScreen(mc.screen)) {
                     out.addAll(visualTopButtons(mc.screen));
                  }

                  return out;
               }

               f = (Field)var13.next();
               if (!Modifier.isStatic(f.getModifiers())) {
                  try {
                     v = f.get(mc.screen);
                     break;
                  } catch (Throwable var11) {
                  }
               }
            }

            if (v instanceof AbstractWidget widget) {
               addWidget(seen, widget, f.getName(), "field");
            } else if (v instanceof Collection) {
               for (Object e : (Collection)v) {
                  if (e instanceof AbstractWidget widget) {
                     addWidget(seen, widget, f.getName(), "fieldCollection");
                  }
               }
            } else if (v instanceof Map<?, ?> m) {
               for (Object ex : m.values()) {
                  if (ex instanceof AbstractWidget widget) {
                     addWidget(seen, widget, f.getName(), "fieldMap");
                  }
               }
            }
         }
      }
   }

   private static void addWidget(Map<AbstractWidget, VisualEditorAudit.WidgetInfo> seen, AbstractWidget widget, String fieldName, String origin) {
      VisualEditorAudit.WidgetInfo info = seen.get(widget);
      if (info == null) {
         info = new VisualEditorAudit.WidgetInfo();
         info.widget = widget;

         try {
            info.label = widget.getMessage().getString();
         } catch (Throwable var7) {
         }

         info.className = widget.getClass().getName();
         if (!fieldName.isEmpty()) {
            info.fieldName = fieldName;
         }

         info.origin = origin;
         seen.put(widget, info);
      } else if (!fieldName.isEmpty() && !info.fieldName.contains(fieldName)) {
         info.fieldName = info.fieldName.isEmpty() ? fieldName : info.fieldName + "," + fieldName;
      }

      try {
         info.x = widget.getX();
         info.y = widget.getY();
         info.w = widget.getWidth();
         info.h = widget.getHeight();
         info.visible = widget.visible;
         info.active = widget.active;
      } catch (Throwable var6) {
      }
   }

   private static VisualEditorAudit.WidgetInfo findWidget(String role) {
      String prop = System.getProperty("ae2lf.probe.visual." + role + "Button", "");
      List<VisualEditorAudit.WidgetInfo> candidates = collectWidgets();
      VisualEditorAudit.WidgetInfo best = null;
      int bestScore = 0;

      for (VisualEditorAudit.WidgetInfo w : candidates) {
         String hay = (w.label + " " + w.className + " " + w.fieldName).toLowerCase();
         int score = scoreWidget(role, hay, w);
         if (score > bestScore) {
            bestScore = score;
            best = w;
         }
      }

      return bestScore > 0 ? best : null;
   }

   private static int scoreWidget(String role, String hay, VisualEditorAudit.WidgetInfo w) {
      int score = 0;
      switch (role) {
         case "open":
            // The quick tabs have overlapping captions. The full editor is on the AE2 gear.
            if (w.className.endsWith("FactoryIconButton") && (hay.contains("jei") || hay.contains("积木")
                  || hay.contains("blocks"))) score += 20;
            if (hay.contains("可视化") || hay.contains("积木") || hay.contains("visual") || hay.contains("blocks") || hay.contains("graph")) {
               score += 10;
            }

            if (hay.contains("save") || hay.contains("upload") || hay.contains("recipe") || hay.contains("保存") || hay.contains("上传") || hay.contains("配方")) {
               score -= 30;
            }
            break;
         case "code":
            if (hay.contains("代码")
               || hay.contains("源码")
               || hay.contains("code")
               || hay.contains("返回")
               || hay.contains("back")
               || hay.contains("return")
               || hay.contains("编辑")
               || hay.contains("editor")) {
               score += 10;
            }

            if (hay.contains("undo") || hay.contains("redo") || hay.contains("refresh") || hay.contains("撤销") || hay.contains("重做") || hay.contains("刷新")) {
               score -= 30;
            }
            break;
         case "save":
            if (hay.contains("save")) {
               score += 20;
            }

            if (hay.contains("保存")) {
               score += 10;
            }

            if (w.label.isEmpty() && w.fieldName.toLowerCase().contains("save")) {
               score += 15;
            }

            if (hay.contains("upload") || hay.contains("上传")) {
               score -= 30;
            }
            break;
         case "undo":
            if (hay.contains("撤销") || hay.contains("undo")) {
               score += 10;
            }

            if (hay.contains("redo") || hay.contains("重做")) {
               score -= 30;
            }
            break;
         case "redo":
            if (hay.contains("重做") || hay.contains("redo")) {
               score += 10;
            }

            if (hay.contains("undo") || hay.contains("撤销")) {
               score -= 30;
            }
            break;
         case "refresh":
            if (hay.contains("刷新")
               || hay.contains("重建")
               || hay.contains("索引")
               || hay.contains("refresh")
               || hay.contains("reload")
               || hay.contains("rebuild")
               || hay.contains("index")) {
               score += 10;
            }
      }

      if ("visualHit".equals(w.origin)) {
         score += 5;
      }

      if (!w.visible) {
         score -= 50;
      }

      if (!w.active) {
         score -= 20;
      }

      if (w.w <= 0 || w.h <= 0) {
         score -= 20;
      }

      return score;
   }

   private static String widgetCandidatesJson() {
      List<Map<String, Object>> list = collectWidgets().stream().map(VisualEditorAudit.WidgetInfo::toMap).toList();
      return new GsonBuilder().disableHtmlEscaping().create().toJson(list);
   }

   private static boolean clickWidget(VisualEditorAudit.WidgetInfo w) {
      if (w == null) {
         return false;
      } else {
         NativeIdInput.click(mc, w.cx(), w.cy(), 0);
         return true;
      }
   }

   private static boolean ensureVisualTick() {
      if (isVisualScreen(mc.screen)) {
         return true;
      } else if (ensureCooldown-- > 0) {
         return false;
      } else {
         if (mc.screen != null && mc.screen.getClass().getSimpleName().equals("FactoryEditorScreen")) {
            VisualEditorAudit.WidgetInfo open = findWidget("open");
            if (open != null) {
               rightClickGear(open);
               ensureCooldown = 20;
            }
         } else if (mc.screen == null && terminalPos != null && mc.player != null) {
            runOnServer(p -> {
               p.closeContainer();
               if (p.level().getBlockEntity(terminalPos) instanceof FactoryBlockEntity host) {
                  host.openMenu(p, MenuLocators.forBlockEntity(host));
               }
            });
            ensureCooldown = 25;
         }

         return false;
      }
   }

   private static void putWidgetNote(VisualEditorAudit.WidgetInfo w) {
   }

   private static Map<String, Integer> familyIdentities(List<VisualEditorAudit.Slot> slots) {
      Map<String, Integer> out = new LinkedHashMap<>();

      for (VisualEditorAudit.Slot s : slots) {
         Object fam = optionalCall(s.raw, "familyMembers", "members", "candidates", "choices", "family", "memberIds");
         out.put(s.key + "#" + s.index, fam == null ? 0 : System.identityHashCode(fam));
      }

      return out;
   }

   private static Map<String, Object> indexSignals(Object screen) {
      Map<String, Object> out = new LinkedHashMap<>();

      for (String name : List.of(
         "visualIndexVersion", "indexVersion", "indexGeneration", "familyIndexVersion", "indexRevision", "refreshCount", "visualRevision"
      )) {
         Method m = findMethod(screen.getClass(), name);
         if (m != null && m.getParameterCount() == 0) {
            try {
               out.put("method:" + name, String.valueOf(m.invoke(screen)));
            } catch (Throwable var8) {
            }
         }
      }

      for (Field f : allFields(screen.getClass())) {
         if (!Modifier.isStatic(f.getModifiers())) {
            String lower = f.getName().toLowerCase();
            if ((lower.contains("index") || lower.contains("cache"))
               && (lower.contains("version") || lower.contains("revision") || lower.contains("generation") || lower.contains("count"))) {
               try {
                  Object v = f.get(screen);
                  if (v instanceof Number || v instanceof Boolean || v instanceof CharSequence) {
                     out.put("field:" + f.getName(), String.valueOf(v));
                  }
               } catch (Throwable var10) {
               }
            }
         }
      }

      try {
         Object index = optionalCall(screen, "index");
         if (index != null) {
            out.put("index.identity", System.identityHashCode(index));

            for (String namex : List.of("entries", "byId", "cache")) {
               Object v = optionalCall(index, namex);
               if (v != null) {
                  out.put("index." + namex + ".identity", System.identityHashCode(v));
                  if (v instanceof Collection<?> c) {
                     out.put("index." + namex + ".size", c.size());
                  } else if (v instanceof Map<?, ?> m) {
                     out.put("index." + namex + ".size", m.size());
                  }
               }
            }
         }
      } catch (Throwable var9) {
      }

      return out;
   }

   private static List<Integer> indexCacheIdentities() {
      try {
         Object screen = requireVisual();

         for (Field f : allFields(screen.getClass())) {
            if (!Modifier.isStatic(f.getModifiers())) {
               String type = f.getType().getSimpleName();
               if (type.equals("VisualItemIndex") || type.equals("VisualResourceIndex")) {
                  f.setAccessible(true);
                  Object index = f.get(screen);
                  if (index != null) {
                     List<Integer> ids = new ArrayList<>();
                     boolean found = false;

                     for (Field mf : allFields(index.getClass())) {
                        if (!Modifier.isStatic(mf.getModifiers()) && Map.class.isAssignableFrom(mf.getType())) {
                           mf.setAccessible(true);
                           if (mf.get(index) instanceof Map<?, ?> mm) {
                              found = true;

                              for (Object value : mm.values()) {
                                 ids.add(System.identityHashCode(value));
                              }
                           }
                        }
                     }

                     if (found) {
                        return ids;
                     }
                  }
               }
            }
         }
      } catch (Throwable var13) {
      }

      return List.of();
   }

   private static int indexCacheEntries() {
      try {
         Object screen = requireVisual();

         for (Field f : allFields(screen.getClass())) {
            if (!Modifier.isStatic(f.getModifiers())) {
               String type = f.getType().getSimpleName();
               if (type.equals("VisualItemIndex") || type.equals("VisualResourceIndex")) {
                  f.setAccessible(true);
                  Object index = f.get(screen);
                  if (index != null) {
                     int total = 0;
                     boolean found = false;

                     for (Field mf : allFields(index.getClass())) {
                        if (!Modifier.isStatic(mf.getModifiers()) && Map.class.isAssignableFrom(mf.getType())) {
                           mf.setAccessible(true);
                           if (mf.get(index) instanceof Map<?, ?> mm) {
                              total += mm.size();
                              found = true;
                           }
                        }
                     }

                     if (found) {
                        return total;
                     }
                  }
               }
            }
         }
      } catch (Throwable var11) {
      }

      return -1;
   }

   private static List<VisualEditorAudit.Slot> editableSlots(VisualEditorAudit.State state) {
      List<VisualEditorAudit.Slot> out = new ArrayList<>();

      for (VisualEditorAudit.Slot s : state.slots) {
         if (s.acceptsItemDrop && nonEmpty(s.selector) && s.area != null) {
            out.add(s);
         }
      }

      return out;
   }

   private static Rect2i visualPanelRect(Object screen) {
      for (String name : List.of("visualPanelArea", "visualPanelBounds", "getVisualPanelArea", "getVisualPanelBounds")) {
         Object v = optionalCall(screen, name);
         Rect2i r = rectOf(v);
         if (r != null) {
            return r;
         }
      }

      return null;
   }

   private static String jeiQuery(String itemId) {
      boolean zh = mc != null && mc.getLanguageManager().getSelected().toLowerCase(Locale.ROOT).startsWith("zh");
      if (itemId == null) {
         return "";
      } else {
         return switch (itemId) {
            case "minecraft:iron_ingot" -> zh ? "@minecraft 铁锭" : "iron ingot";
            case "minecraft:gold_ingot" -> zh ? "@minecraft 金锭" : "gold ingot";
            case "minecraft:stone" -> zh ? "@minecraft 石头" : "stone";
            case "minecraft:diamond" -> zh ? "@minecraft 钻石" : "diamond";
            case "minecraft:emerald" -> zh ? "@minecraft 绿宝石" : "emerald";
            case "minecraft:redstone" -> zh ? "@minecraft 红石粉" : "redstone";
            case "minecraft:water" -> zh ? "@minecraft 水" : "water";
            default -> itemId.contains(":") ? itemId.substring(itemId.indexOf(58) + 1) : itemId;
         };
      }
   }

   private static Rect2i guiRectForSearch(Screen screen) {
      Rect2i panel = visualPanelRect(screen);
      if (panel != null) {
         return panel;
      } else {
         Object left = optionalCall(screen, "getGuiLeft");
         Object top = optionalCall(screen, "getGuiTop");
         Object width = optionalCall(screen, "getXSize");
         Object height = optionalCall(screen, "getYSize");
         return left instanceof Number l && top instanceof Number t && width instanceof Number w && height instanceof Number h
            ? new Rect2i(l.intValue(), t.intValue(), w.intValue(), h.intValue())
            : new Rect2i(screen.width / 4, screen.height / 4, screen.width / 2, screen.height / 2);
      }
   }

   private static double numValue(Object value) {
      return value instanceof Number n ? n.doubleValue() : 0.0;
   }

   private static boolean rectIntersects(Rect2i a, Rect2i b) {
      return a.getX() < b.getX() + b.getWidth()
         && a.getX() + a.getWidth() > b.getX()
         && a.getY() < b.getY() + b.getHeight()
         && a.getY() + a.getHeight() > b.getY();
   }

   private static Object canvasNumber(Object screen, String name) {
      Object v = optionalCall(screen, name);
      if (v instanceof Number) {
         return v;
      } else {
         try {
            Field f = findField(screen.getClass(), name);
            if (f != null) {
               f.setAccessible(true);
               v = f.get(screen);
               if (v instanceof Number) {
                  return v;
               }
            }
         } catch (Throwable var4) {
         }

         return v;
      }
   }

   private static VisualEditorAudit.HitTarget findDeviceLabelTarget(Object screen) {
      optionalCall(screen, "visualPanelArea", "visualPanelBounds", "resourceSlots");
      Object oxObj = canvasNumber(screen, "originX");
      Object oyObj = canvasNumber(screen, "originY");
      Object scObj = canvasNumber(screen, "scale");
      if (oxObj instanceof Number oxN && oyObj instanceof Number oyN && scObj instanceof Number scN) {
         double ox = oxN.doubleValue();
         double oy = oyN.doubleValue();
         double sc = scN.doubleValue();
         Object hitsObj = optionalCall(screen, "fieldHits");
         if (!(hitsObj instanceof List)) {
            try {
               Field boxesField = findField(screen.getClass(), "inspectorBoxes");
               Field bindingsField = findField(screen.getClass(), "boxBindings");
               Map<?, ?> bindings = null;
               if (bindingsField != null) {
                  bindingsField.setAccessible(true);
                  if (bindingsField.get(screen) instanceof Map<?, ?> m) {
                     bindings = m;
                  }
               }

               if (boxesField != null) {
                  boxesField.setAccessible(true);
                  if (boxesField.get(screen) instanceof List<?> boxes) {
                     Rect2i panel = visualPanelRect(screen);
                     VisualEditorAudit.HitTarget best = null;
                     int bestScore = Integer.MIN_VALUE;

                     for (Object box : boxes) {
                        if (box != null) {
                           Object vis = optionalCall(box, "isVisible");
                           boolean visible = vis == null || boolOf(vis);
                           String path = "";
                           if (bindings != null) {
                              Object binding = bindings.get(box);
                              if (binding != null) {
                                 path = stringOf(optionalCall(binding, "path"));
                              }
                           }

                           String shownValue = stringOf(optionalCall(box, "getValue"));
                           int score = 0;
                           if (visible) {
                              score += 4;
                           }

                           if (!shownValue.isEmpty() && !shownValue.contains(":") && !shownValue.startsWith("#")) {
                              score += 4;
                           }

                           if (!path.isEmpty()) {
                              if (path.contains("from") || path.contains("into") || path.contains("target") || path.contains("tags") || path.contains("dest")) {
                                 score += 3;
                              } else if (path.contains("selector") || path.contains("condition")) {
                                 score -= 5;
                              }
                           }

                           int bx = (int)Math.round(numValue(optionalCall(box, "getX")));
                           int by = (int)Math.round(numValue(optionalCall(box, "getY")));
                           int bw = (int)Math.round(numValue(optionalCall(box, "getWidth")));
                           int bh = (int)Math.round(numValue(optionalCall(box, "getHeight")));
                           if (bw >= 4 && bh >= 4) {
                              Rect2i rect = new Rect2i(
                                 (int)Math.round(ox + bx * sc),
                                 (int)Math.round(oy + by * sc),
                                 Math.max(1, (int)Math.round(bw * sc)),
                                 Math.max(1, (int)Math.round(bh * sc))
                              );
                              if (panel != null && rectIntersects(rect, panel)) {
                                 score++;
                              }

                              if (score > bestScore) {
                                 bestScore = score;
                                 best = new VisualEditorAudit.HitTarget();
                                 best.area = rect;
                                 best.info.put("kind", "inspectorEditBox");
                                 best.info.put("path", path);
                                 best.info.put("value", shownValue);
                                 best.info.put("rect", rectMap(rect));
                              }
                           }
                        }
                     }

                     if (best != null) {
                        return best;
                     }
                  }
               }
            } catch (Throwable var34) {
            }

            return null;
         } else if (!(hitsObj instanceof List<?> hits)) {
            return null;
         } else {
            Rect2i panel = visualPanelRect(screen);
            VisualEditorAudit.HitTarget best = null;
            int bestScore = 0;

            for (Object h : hits) {
               String kind = stringOf(optionalCall(h, "kind"));
               String pathx = stringOf(optionalCall(h, "path"));
               if (!kind.equals("selector") && !kind.equals("search") && !kind.equals("badge")) {
                  int scorex = 0;
                  if (List.of("tags", "dest", "target", "usingContainer", "destinations", "labels").contains(pathx)) {
                     scorex += 5;
                  } else if (pathx.contains("dest") || pathx.contains("tag") || pathx.contains("container") || pathx.contains("label")) {
                     scorex += 3;
                  }

                  if (kind.equals("text")) {
                     scorex++;
                  }

                  if (scorex > 0) {
                     Rect2i rectx = new Rect2i(
                        (int)Math.round(ox + numValue(optionalCall(h, "x")) * sc),
                        (int)Math.round(oy + numValue(optionalCall(h, "y")) * sc),
                        (int)Math.round(numValue(optionalCall(h, "w")) * sc),
                        (int)Math.round(numValue(optionalCall(h, "h")) * sc)
                     );
                     if (rectx.getWidth() >= 4 && rectx.getHeight() >= 4 && (panel == null || rectIntersects(rectx, panel)) && scorex > bestScore) {
                        bestScore = scorex;
                        best = new VisualEditorAudit.HitTarget();
                        best.area = rectx;
                        best.info.put("kind", kind);
                        best.info.put("nodeId", stringOf(optionalCall(h, "nodeId")));
                        best.info.put("path", pathx);
                        best.info.put("label", stringOf(optionalCall(h, "label")));
                        best.info.put("text", stringOf(optionalCall(h, "text")));
                        best.info.put("rect", rectMap(rectx));
                     }
                  }
               }
            }

            return best;
         }
      } else {
         return null;
      }
   }

   private static List<VisualEditorAudit.WidgetInfo> visualTopButtons(Object screen) {
      List<VisualEditorAudit.WidgetInfo> out = new ArrayList<>();
      Object oxObj = canvasNumber(screen, "originX");
      Object oyObj = canvasNumber(screen, "originY");
      Object scObj = canvasNumber(screen, "scale");
      if (oxObj instanceof Number oxN && oyObj instanceof Number oyN && scObj instanceof Number scN) {
         double ox = oxN.doubleValue();
         double oy = oyN.doubleValue();
         double sc = scN.doubleValue();
         Object hitsObj = optionalCall(screen, "topHits");
         if (!(hitsObj instanceof List)) {
            Field hf = findField(screen.getClass(), "topHits");
            if (hf != null) {
               try {
                  hf.setAccessible(true);
                  hitsObj = hf.get(screen);
               } catch (Throwable var23) {
               }
            }
         }

         if (hitsObj instanceof List) {
            for (Object h : (List)hitsObj) {
               if (stringOf(optionalCall(h, "kind")).equals("top")) {
                  VisualEditorAudit.WidgetInfo info = new VisualEditorAudit.WidgetInfo();
                  info.widget = null;
                  info.label = stringOf(optionalCall(h, "label"));
                  String arg = stringOf(optionalCall(h, "arg"));
                  info.className = "VisualHit:top";
                  info.fieldName = "topHits:" + arg;
                  info.origin = "visualHit";
                  info.x = (int)Math.round(ox + numValue(optionalCall(h, "x")) * sc);
                  info.y = (int)Math.round(oy + numValue(optionalCall(h, "y")) * sc);
                  info.w = (int)Math.round(numValue(optionalCall(h, "w")) * sc);
                  info.h = (int)Math.round(numValue(optionalCall(h, "h")) * sc);
                  info.visible = true;
                  Object enabled = optionalCall(h, "enabled");
                  info.active = enabled == null || boolOf(enabled);
                  out.add(info);
               }
            }
         }

         if (out.isEmpty()) {
            try {
               Field bf = findField(screen.getClass(), "topButtons");
               if (bf != null) {
                  bf.setAccessible(true);
                  Object rawButtons = bf.get(screen);
                  if (rawButtons instanceof List) {
                     for (Object b : (List)rawButtons) {
                        if (b != null) {
                           String action = stringOf(optionalCall(b, "action"));
                           String labelKey = stringOf(optionalCall(b, "labelKey"));
                           VisualEditorAudit.WidgetInfo info = new VisualEditorAudit.WidgetInfo();
                           info.widget = null;
                           info.label = action + " " + labelKey;
                           info.className = "VisualTopButton:" + action;
                           info.fieldName = "topButtons:" + action;
                           info.origin = "visualHit";
                           info.x = (int)Math.round(ox + numValue(optionalCall(b, "x")) * sc);
                           info.y = (int)Math.round(oy + numValue(optionalCall(b, "y")) * sc);
                           info.w = Math.max(1, (int)Math.round(numValue(optionalCall(b, "w")) * sc));
                           info.h = Math.max(1, (int)Math.round(16.0 * sc));
                           info.visible = true;
                           info.active = true;
                           out.add(info);
                        }
                     }
                  }
               }
            } catch (Throwable var24) {
            }
         }

         return out;
      } else {
         return out;
      }
   }

   private static VisualEditorAudit.Slot chooseProtectedSlot(VisualEditorAudit.State state, String kind) {
      VisualEditorAudit.Slot best = null;
      int bestScore = 0;

      for (VisualEditorAudit.Slot s : state.slots) {
         if (s.area != null) {
            String sel = s.selector.toLowerCase();
            String key = s.key.toLowerCase();
            String raw = (s.rawState + " " + s.raw.getClass().getName()).toLowerCase();
            int score = 0;
            if (kind.equals("device")) {
               boolean labelWords = raw.contains("label")
                  || raw.contains("device")
                  || raw.contains("header")
                  || raw.contains("port")
                  || raw.contains("alias")
                  || key.contains("label")
                  || key.contains("device")
                  || key.contains("header");
               boolean deviceName = sel.matches(".*\\b(input|buffer|output|ready|source|sink|target|machine|device|channel)\\b.*")
                  || key.matches(".*\\b(input|buffer|output|ready|source|sink|target|machine|device|channel)\\b.*");
               if (!s.acceptsItemDrop) {
                  score++;
               }

               if (labelWords || deviceName) {
                  score += 3;
               }

               if (sel.contains("minecraft:") || sel.contains("#")) {
                  score -= 2;
               }
            } else {
               if (!s.acceptsItemDrop) {
                  score += 3;
               }

               if (sel.contains("#") || sel.contains("&") || sel.contains(",") || sel.contains(" ")) {
                  score += 2;
               }

               if (raw.contains("composite")
                  || raw.contains("protected")
                  || raw.contains("selector")
                  || raw.contains("tag")
                  || raw.contains("family")
                  || raw.contains("compound")) {
                  score += 2;
               }

               if (key.contains("composite") || key.contains("selector") || key.contains("family") || key.contains("label")) {
                  score++;
               }
            }

            if (score > bestScore) {
               bestScore = score;
               best = s;
            }
         }
      }

      return bestScore >= 3 ? best : null;
   }

   private static Rect2i propertyRect(String name) {
      String raw = System.getProperty(name, "");
      if (raw.isBlank()) {
         return null;
      } else {
         String[] parts = raw.split(",");
         if (parts.length != 4) {
            return null;
         } else {
            try {
               return new Rect2i(
                  Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim()), Integer.parseInt(parts[2].trim()), Integer.parseInt(parts[3].trim())
               );
            } catch (NumberFormatException var4) {
               return null;
            }
         }
      }
   }

   private static boolean itemRegistered(String itemId) {
      for (Item item : BuiltInRegistries.ITEM) {
         if (BuiltInRegistries.ITEM.getKey(item).toString().equals(itemId)) {
            return true;
         }
      }

      return false;
   }

   private static Map<String, Object> debugInspectorBoxes(Object screen) {
      Map<String, Object> out = new LinkedHashMap<>();

      try {
         out.put("originX", String.valueOf(canvasNumber(screen, "originX")));
         out.put("originY", String.valueOf(canvasNumber(screen, "originY")));
         out.put("scale", String.valueOf(canvasNumber(screen, "scale")));
         out.put("panel", rectMap(visualPanelRect(screen)));
         Field bf = findField(screen.getClass(), "inspectorBoxes");
         out.put("boxesField", bf == null ? "missing" : "present");
         if (bf != null) {
            bf.setAccessible(true);
            Object val = bf.get(screen);
            out.put("boxesType", val == null ? "null" : val.getClass().getName());
            if (val instanceof List<?> list) {
               out.put("count", list.size());
               List<String> rows = new ArrayList<>();

               for (Object box : list) {
                  if (box != null) {
                     rows.add(
                        "value="
                           + stringOf(optionalCall(box, "getValue"))
                           + " visible="
                           + optionalCall(box, "isVisible")
                           + " x="
                           + optionalCall(box, "getX")
                           + " y="
                           + optionalCall(box, "getY")
                           + " w="
                           + optionalCall(box, "getWidth")
                           + " h="
                           + optionalCall(box, "getHeight")
                     );
                  }
               }

               out.put("rows", rows);
            }
         }

         out.put("selectedNodeId", String.valueOf(optionalCall(screen, "selectedNodeId")));
      } catch (Throwable var8) {
         out.put("error", rootMessage(var8));
      }

      return out;
   }

   private static Map<String, Object> debugWorkspaceWheel(Object screen) {
      Map<String, Object> out = new LinkedHashMap<>();

      try {
         Field sf = findField(screen.getClass(), "workspaceScroll");
         if (sf == null) {
            sf = findField(screen.getClass(), "scroll");
         }

         if (sf != null) {
            sf.setAccessible(true);
            out.put("scrollBefore", String.valueOf(sf.get(screen)));
         }

         Rect2i panel = visualPanelRect(screen);
         int sw = mc.getWindow().getGuiScaledWidth();
         int sh = mc.getWindow().getGuiScaledHeight();
         double cx = panel == null ? sw * 0.55 : panel.getX() + panel.getWidth() * 0.6;
         double cy = panel == null ? sh * 0.55 : panel.getY() + panel.getHeight() * 0.55;
         out.put("panel", rectMap(panel));
         out.put("pointer", cx + "," + cy);
         Object ret = call(screen, "mouseScrolled", new Class[]{double.class, double.class, double.class, double.class}, cx, cy, 0.0, -1.0);
         out.put("callReturn", String.valueOf(ret));
         if (sf != null) {
            out.put("scrollAfter", String.valueOf(sf.get(screen)));
         }

         Object ox = optionalCall(screen, "scale");
         out.put("scale", String.valueOf(ox));

         for (String n : List.of("originX", "originY")) {
            Field f = findField(screen.getClass(), n);
            if (f != null) {
               f.setAccessible(true);
               out.put(n, String.valueOf(f.get(screen)));
            }
         }
      } catch (Throwable var15) {
         out.put("error", rootMessage(var15));
      }

      return out;
   }

   private static Map<String, Object> bufferForComparison(Map<String, Object> raw) {
      Map<String, Object> copy = new LinkedHashMap<>();
      if (raw != null) {
         for (Entry<String, Object> e : raw.entrySet()) {
            String key = e.getKey() == null ? "" : e.getKey();
            if (!key.contains("pendingTooltip") && !key.toLowerCase(Locale.ROOT).contains("tooltip")) {
               copy.put(key, e.getValue());
            }
         }
      }

      return copy;
   }

   private static Map<String, Object> inputBufferState(Object screen) {
      Map<String, Object> out = new LinkedHashMap<>();

      try {
         if (mc.player != null && mc.player.containerMenu != null) {
            ItemStack carried = mc.player.containerMenu.getCarried();
            out.put("carried", carried != null && !carried.isEmpty() ? BuiltInRegistries.ITEM.getKey(carried.getItem()) + " x" + carried.getCount() : "empty");
         }
      } catch (Throwable var12) {
         out.put("carriedError", rootMessage(var12));
      }

      try {
         out.put(
            "mainHand",
            mc.player == null
               ? null
               : BuiltInRegistries.ITEM.getKey(mc.player.getMainHandItem().getItem()).toString() + " x" + mc.player.getMainHandItem().getCount()
         );
      } catch (Throwable var10) {
      }

      try {
         out.put(
            "offHand",
            mc.player == null
               ? null
               : BuiltInRegistries.ITEM.getKey(mc.player.getOffhandItem().getItem()).toString() + " x" + mc.player.getOffhandItem().getCount()
         );
      } catch (Throwable var9) {
      }

      if (screen != null) {
         for (Field f : allFields(screen.getClass())) {
            if (!Modifier.isStatic(f.getModifiers())) {
               String lower = f.getName().toLowerCase();
               if (lower.contains("drag") || lower.contains("ghost") || lower.contains("pending") || lower.contains("buffer") || lower.contains("carried")) {
                  try {
                     Object v = f.get(screen);
                     if (v == null) {
                        out.put("screen." + f.getName(), "null");
                     } else if (v instanceof Number || v instanceof Boolean || v instanceof CharSequence || v instanceof Enum) {
                        out.put("screen." + f.getName(), String.valueOf(v));
                     } else if (v instanceof Collection<?> c) {
                        out.put("screen." + f.getName() + "#size", c.size());
                     } else if (v instanceof Map<?, ?> m) {
                        out.put("screen." + f.getName() + "#size", m.size());
                     } else if (v instanceof ItemStack st) {
                        out.put("screen." + f.getName(), st.isEmpty() ? "empty" : BuiltInRegistries.ITEM.getKey(st.getItem()).toString());
                     } else {
                        out.put("screen." + f.getName(), "type:" + v.getClass().getSimpleName());
                     }
                  } catch (Throwable var11) {
                  }
               }
            }
         }
      }

      return out;
   }

   private static int count(String text, char ch) {
      int n = 0;

      for (int i = 0; i < text.length(); i++) {
         if (text.charAt(i) == ch) {
            n++;
         }
      }

      return n;
   }

   private static List<Map<String, Object>> fingerprintsExcept(List<VisualEditorAudit.Slot> slots, int exceptIndex) {
      List<Map<String, Object>> out = new ArrayList<>();

      for (VisualEditorAudit.Slot s : slots) {
         if (s.index != exceptIndex) {
            out.add(s.toMap(false));
         }
      }

      return out;
   }

   private static List<String> changedKeys(List<VisualEditorAudit.Slot> before, List<VisualEditorAudit.Slot> after) {
      List<String> out = new ArrayList<>();
      int n = Math.max(before.size(), after.size());

      for (int i = 0; i < n; i++) {
         VisualEditorAudit.Slot a = i < before.size() ? before.get(i) : null;
         VisualEditorAudit.Slot b = i < after.size() ? after.get(i) : null;
         if (a == null || b == null || slotChanged(a, b)) {
            out.add((a != null ? a.key : b.key) + "#" + i);
         }
      }

      return out;
   }

   private static List<String> changedKeysExcept(List<VisualEditorAudit.Slot> before, List<VisualEditorAudit.Slot> after, int exceptIndex) {
      List<String> out = changedKeys(before, after);
      out.removeIf(k -> k.endsWith("#" + exceptIndex));
      return out;
   }

   private static List<String> changedStableKeysExcept(List<VisualEditorAudit.Slot> before, List<VisualEditorAudit.Slot> after, int exceptIndex) {
      List<String> out = changedStableKeys(before, after);
      out.removeIf(k -> k.endsWith("#" + exceptIndex));
      return out;
   }

   private static boolean slotFullyOnScreen(VisualEditorAudit.Slot s) {
      if (s.area != null && s.area.getWidth() > 0 && s.area.getHeight() > 0) {
         try {
            Object screen = mc.screen;
            if (screen != null) {
               Method fm = findMethod(screen.getClass(), "fullSlotArea", String.class);
               if (fm != null) {
                  Rect2i full = rectOf(fm.invoke(screen, s.key));
                  if (full != null
                     && full.getWidth() > 0
                     && full.getHeight() > 0
                     && (s.area.getWidth() < full.getWidth() || s.area.getHeight() < full.getHeight())) {
                     return false;
                  }
               }
            }
         } catch (Throwable var8) {
         }

         int sw = mc.screen == null ? mc.getWindow().getGuiScaledWidth() : mc.screen.width;
         int sh = mc.screen == null ? mc.getWindow().getGuiScaledHeight() : mc.screen.height;
         int x = s.area.getX();
         int y = s.area.getY();
         int w = s.area.getWidth();
         int h = s.area.getHeight();
         if (x >= 0 && y >= 0 && x + w <= sw && y + h <= sh) {
            Rect2i panel = visualPanelRect(mc.screen);
            return panel == null
               || x >= panel.getX() && x + w <= panel.getX() + panel.getWidth() && y >= panel.getY() + 16 && y + h <= panel.getY() + panel.getHeight();
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private static void wheelWorkspace(double notches) {
      Object screen = mc.screen;
      if (screen != null) {
         Rect2i panel = visualPanelRect(screen);
         int sw = mc.getWindow().getGuiScaledWidth();
         int sh = mc.getWindow().getGuiScaledHeight();
         double cx = panel == null ? sw * 0.55 : panel.getX() + panel.getWidth() * 0.6;
         double cy = panel == null ? sh * 0.55 : panel.getY() + panel.getHeight() * 0.55;

         try {
            call(screen, "mouseScrolled", new Class[]{double.class, double.class, double.class, double.class}, cx, cy, 0.0, -notches);
         } catch (Throwable var11) {
         }
      }
   }

   private static void resetWorkspaceScrollToTop() {
      for (int i = 0; i < 100; i++) {
         wheelWorkspace(-1.0);
      }
   }

   private static VisualEditorAudit.Slot firstFamilySlot(VisualEditorAudit.State state, int minMembers) {
      VisualEditorAudit.Slot best = null;
      int bestScore = Integer.MAX_VALUE;

      for (VisualEditorAudit.Slot s : state.slots) {
         int size = s.familyMembers.size();
         String sel = s.selector == null ? "" : s.selector.trim();
         String key = s.key == null ? "" : s.key;
         String path = s.path == null ? "" : s.path;
         if (!key.contains("condition")
            && !key.contains("cond[")
            && !key.contains("@root")
            && !key.contains("#root")
            && !path.contains("condition")
            && !path.contains("cond[")
            && !path.contains("@root")
            && !path.contains("#root")
            && (
               minMembers >= 2
                  ? sel.equals("#minecraft:planks")
                  : sel.equals("#c:ingots/netherite") || sel.equals("minecraft:netherite_ingo?") || sel.equals("minecraft:netherite_ingot")
            )
            && (minMembers == 1 ? size == 1 : size >= 2)
            && nonEmpty(s.currentMember)
            && slotFullyOnScreen(s)) {
            int score = Math.min(size, 400);
            if (score < bestScore) {
               bestScore = score;
               best = s;
            }
         }
      }

      return best;
   }

   private static List<String> familySummary(VisualEditorAudit.State state) {
      List<String> out = new ArrayList<>();

      for (VisualEditorAudit.Slot s : state.slots) {
         out.add(
            s.index
               + ":"
               + s.selector
               + " members="
               + s.familyMembers.size()
               + " current="
               + s.currentMember
               + " accepts="
               + s.acceptsItemDrop
               + " area="
               + rectMap(s.area)
         );
      }

      return out;
   }

   private static String currentMemberOf(List<VisualEditorAudit.Slot> slots, int index, String key) {
      VisualEditorAudit.Slot s = index >= 0 && index < slots.size() ? slots.get(index) : null;
      if (s != null && !s.key.equals(key)) {
         s = findSlotByKey(slots, key);
      }

      return s == null ? "" : s.currentMember;
   }

   private static String[] findRichNativeConditionNode() throws Exception {
      Object screen = requireVisual();
      Object document = null;

      for (Field f : allFields(screen.getClass())) {
         if (!Modifier.isStatic(f.getModifiers())) {
            String name = f.getName();
            if (name.equals("doc") || name.equals("document")) {
               f.setAccessible(true);
               Object value = f.get(screen);
               if (value != null && findMethod(value.getClass(), "rootNodes") != null) {
                  document = value;
                  break;
               }
            }
         }
      }

      if (document == null) {
         return null;
      } else {
         Object rootValue = call(document, "rootNodes", new Class[0]);
         ArrayDeque<Object> queue = new ArrayDeque<>();
         if (rootValue instanceof List) {
            for (Object item : (List)rootValue) {
               if (item != null) {
                  queue.addLast(item);
               }
            }
         }

         while (!queue.isEmpty()) {
            Object node = queue.removeFirst();
            Class<?> type = node.getClass();
            String simple = type.getSimpleName();
            if (simple.equals("NativeIf") || simple.equals("NativeWhile")) {
               Field cf = findField(type, "condition");
               if (cf != null) {
                  cf.setAccessible(true);
                  if (cf.get(node) instanceof String cond && (cond.contains(" and ") || cond.contains(" or ") || cond.contains("not "))) {
                     Field idf = findField(type, "id");
                     if (idf != null) {
                        idf.setAccessible(true);
                        return new String[]{String.valueOf(idf.get(node)), "condition"};
                     }
                  }
               }
            }

            for (String childName : List.of("body", "elseBody", "otherwise", "branches")) {
               Field child = findField(type, childName);
               if (child != null) {
                  child.setAccessible(true);
                  Object cv = child.get(node);
                  if (cv instanceof List) {
                     for (Object itemx : (List)cv) {
                        if (itemx != null && !(itemx instanceof CharSequence) && !(itemx instanceof Number)) {
                           queue.addLast(itemx);
                        }
                     }
                  } else if (cv != null && !(cv instanceof CharSequence) && !(cv instanceof Number)) {
                     queue.addLast(cv);
                  }
               }
            }
         }

         return null;
      }
   }

   private static Object readMember(Object obj, String name) {
      if (obj == null) {
         return null;
      } else {
         Object v = optionalCall(obj, name);
         if (v != null) {
            return v;
         } else {
            try {
               Field f = findField(obj.getClass(), name);
               if (f != null) {
                  f.setAccessible(true);
                  return f.get(obj);
               }
            } catch (Throwable var4) {
            }

            return null;
         }
      }
   }

   private static Rect2i rectFromValue(Object v) {
      Rect2i r = rectOf(v);
      if (r != null) {
         return r;
      } else if (v == null) {
         return null;
      } else {
         Object x = readMember(v, "x");
         Object y = readMember(v, "y");
         Object w = readMember(v, "w");
         Object h = readMember(v, "h");
         if (w == null) {
            w = readMember(v, "width");
         }

         if (h == null) {
            h = readMember(v, "height");
         }

         return x instanceof Number && y instanceof Number && w instanceof Number && h instanceof Number
            ? new Rect2i(((Number)x).intValue(), ((Number)y).intValue(), ((Number)w).intValue(), ((Number)h).intValue())
            : null;
      }
   }

   private static Rect2i paletteBlockRect(String type) throws Exception {
      Object screen = requireVisual();
      Object oxObj = canvasNumber(screen, "originX");
      Object oyObj = canvasNumber(screen, "originY");
      Object scObj = canvasNumber(screen, "scale");
      if (oxObj instanceof Number ox && oyObj instanceof Number oy && scObj instanceof Number sc) {
         double oxd = ox.doubleValue();
         double oyd = oy.doubleValue();
         double scd = sc.doubleValue();

         for (String fieldName : List.of("paletteHits", "paletteRows")) {
            Field f = findField(screen.getClass(), fieldName);
            if (f != null) {
               f.setAccessible(true);
               Object value = f.get(screen);
               if (value instanceof List) {
                  for (Object item : (List)value) {
                     if (item != null
                        && (
                           fieldName.equals("paletteHits")
                              ? "palette".equals(stringOf(readMember(item, "kind"))) && type.equals(stringOf(readMember(item, "arg")))
                              : !boolOf(readMember(item, "header")) && type.equals(stringOf(readMember(item, "type")))
                        )) {
                        int x = (int)Math.round(numValue(readMember(item, "x")));
                        int y = (int)Math.round(numValue(readMember(item, "y")));
                        int w = (int)Math.round(numValue(readMember(item, "w")));
                        int h = (int)Math.round(numValue(readMember(item, "h")));
                        if (w >= 4 && h >= 4) {
                           return new Rect2i((int)Math.round(oxd + x * scd), (int)Math.round(oyd + y * scd), (int)Math.round(w * scd), (int)Math.round(h * scd));
                        }
                     }
                  }
               }
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private static Map<String, Object> paletteDragState(Object screen) {
      Map<String, Object> out = new LinkedHashMap<>();
      boolean dragging = false;
      Rect2i snap = null;
      Object drag = readMember(screen, "drag");
      if (drag != null) {
         dragging = boolOf(readMember(drag, "dragging"));
         snap = rectFromValue(readMember(drag, "snap"));
         Object plan = readMember(screen, "dragPlan");
         if (snap == null && plan != null) {
            snap = rectFromValue(readMember(plan, "snap"));
         }
      }

      if (!dragging) {
         dragging = boolOf(readMember(screen, "mainDragging"));
      }

      if (snap == null) {
         snap = rectFromValue(readMember(screen, "mainDragSnapRect"));
      }

      if (snap == null) {
         Object plan = readMember(screen, "dragPlan");
         if (plan != null) {
            snap = rectFromValue(readMember(plan, "snap"));
         }
      }

      out.put("dragging", dragging);
      out.put("snap", snap);
      out.put("snapRect", rectMap(snap));
      return out;
   }

   private static final class EditScreenshotTask extends VisualEditorAudit.Task {
    int settle; String s1 = "", s2 = "", s3 = "";
    String sample = "import Input,Output\nwhile true do\n    get 64 #c:ingots from Input\n    put 64 #c:ingots into Output\n    wait 20 tick";
    EditScreenshotTask() { super("prototype-edit-direct-parameters", "Direct click edit lightweight resource/complex nodeId fields with keyboard/paste/Enter/Esc/Ctrl+Z and capture real screenshots", 900); }
    Object ui() { try { return VisualEditorAudit.readMember(VisualEditorAudit.mc.screen, "blocks"); } catch (Throwable t) { return null; } }
    String src() { Object s = VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "editorSource"); if (s == null) s = VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "currentEditorSource"); return String.valueOf(s); }
    Result tick(int age) throws Exception {
        if (phase == 0) { if (VisualEditorAudit.mc.screen == null) return null; if (++settle < 12) return null; VisualEditorAudit.call(VisualEditorAudit.mc.screen, "setEditorSource", new Class[]{String.class}, sample); phase = 1; settle = 0; return null; }
        if (phase == 1) { if (++settle < 8) return null; Object u = ui(); VisualEditorAudit.call(u, "click", new Class[]{int.class, int.class}, 250, 74); phase = 2; settle = 0; return null; }
        if (phase == 2) { if (++settle < 4) return null; Object u = ui(); if (!Boolean.TRUE.equals(VisualEditorAudit.optionalCall(u, "isTextEditing"))) return Result.fail("resource field did not open text editor"); if (!VisualEditorAudit.snap("prototype-edit-resource-selected-zh")) return null; VisualEditorAudit.call(u, "pasteText", new Class[]{String.class}, "minecraft:diamond"); phase = 3; settle = 0; return null; }
        if (phase == 3) { if (++settle < 4) return null; Object u = ui(); if (!VisualEditorAudit.snap("prototype-edit-resource-typed-zh")) return null; VisualEditorAudit.call(u, "keyPressed", new Class[]{int.class, int.class}, 257, 0); phase = 4; settle = 0; return null; }
        if (phase == 4) { if (++settle < 5) return null; Object u = ui(); s1 = src(); if (!VisualEditorAudit.snap("prototype-edit-resource-committed-zh")) return null; VisualEditorAudit.call(u, "keyPressed", new Class[]{int.class, int.class}, 90, 2); phase = 5; settle = 0; return null; }
        if (phase == 5) { if (++settle < 5) return null; s2 = src(); if (!VisualEditorAudit.snap("prototype-edit-resource-undone-zh")) return null; VisualEditorAudit.call(VisualEditorAudit.mc.screen, "setEditorSource", new Class[]{String.class}, SEED_CODE); phase = 6; settle = 0; return null; }
        if (phase == 6) { if (++settle < 8) return null; Object u = ui(); VisualEditorAudit.call(u, "click", new Class[]{int.class, int.class}, 120, 88); phase = 7; settle = 0; return null; }
        if (phase == 7) { if (++settle < 4) return null; Object u = ui(); if (!Boolean.TRUE.equals(VisualEditorAudit.optionalCall(u, "isTextEditing"))) return Result.fail("complex transfer row did not open nodeId field editor"); if (!VisualEditorAudit.snap("prototype-edit-complex-selected-zh")) return null; VisualEditorAudit.call(u, "pasteText", new Class[]{String.class}, "#minecraft:planks"); phase = 8; settle = 0; return null; }
        if (phase == 8) { if (++settle < 4) return null; Object u = ui(); if (!VisualEditorAudit.snap("prototype-edit-complex-typed-zh")) return null; VisualEditorAudit.call(u, "keyPressed", new Class[]{int.class, int.class}, 257, 0); phase = 9; settle = 0; return null; }
        if (phase == 9) { if (++settle < 5) return null; Object u = ui(); s3 = src(); if (!VisualEditorAudit.snap("prototype-edit-complex-committed-zh")) return null; VisualEditorAudit.call(u, "keyPressed", new Class[]{int.class, int.class}, 90, 2); phase = 10; settle = 0; return null; }
        if (phase == 10) { if (++settle < 5) return null; String s4 = src(); if (!VisualEditorAudit.snap("prototype-edit-complex-undone-zh")) return null; Result r = Result.ok(); r.put("afterResourceCommit", src()); r.put("complexAfterUndo", s4); r.check("resource paste+Enter changed source", s1.contains("get 64 minecraft:diamond from Input"), s1); r.check("resource Ctrl+Z restored source", s2.contains("get 64 #c:ingots from Input"), s2); r.check("complex nodeId field commit changed selector only", s3.contains("#minecraft:planks") && s3.startsWith("# VisualEditorAudit"), s3.substring(0, Math.min(220, s3.length()))); r.check("complex Ctrl+Z restored original selector and preserved source shape", s4.equals(SEED_CODE), "len=" + s4.length()); return r; }
        return null;
    }
}

private static final class CleanupTask extends VisualEditorAudit.Task {
      CompletableFuture<?> reload;
      int settle;

      CleanupTask() {
         super("restore-original-ui", "Restore original GUI scale and language after audit and prove final screen state", 900);
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            this.note = "restoring original gui scale and language";
            if (VisualEditorAudit.originalUiSaved) {
               VisualEditorAudit.mc.options.guiScale().set(VisualEditorAudit.originalGuiScale);
               VisualEditorAudit.resizeUi();
               if (!VisualEditorAudit.originalLanguageCode.isEmpty()
                  && !VisualEditorAudit.originalLanguageCode.equals(VisualEditorAudit.mc.options.languageCode)) {
                  VisualEditorAudit.mc.getLanguageManager().setSelected(VisualEditorAudit.originalLanguageCode);
                  VisualEditorAudit.mc.options.languageCode = VisualEditorAudit.originalLanguageCode;
                  this.reload = VisualEditorAudit.mc.reloadResourcePacks();
               }
            }

            this.phase = 1;
            this.settle = 0;
            return null;
         } else if (this.reload == null || this.reload.isDone() && VisualEditorAudit.mc.getOverlay() == null) {
            if (++this.settle < 12) {
               return null;
            } else {
               this.note = "capturing final restored state";
               if (!VisualEditorAudit.snap("final-restored")) {
                  return null;
               } else {
                  VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
                  r.put("originalGuiScale", VisualEditorAudit.originalGuiScale);
                  r.put("restoredGuiScaleOption", VisualEditorAudit.mc.options.guiScale().get());
                  r.put("originalLanguageCode", VisualEditorAudit.originalLanguageCode);
                  r.put("restoredLanguageCode", VisualEditorAudit.mc.options.languageCode);
                  r.put("window", VisualEditorAudit.windowInfo());
                  r.put("screen", VisualEditorAudit.mc.screen == null ? null : VisualEditorAudit.mc.screen.getClass().getName());
                  r.check(
                     "gui scale restored to original option",
                     (Integer)VisualEditorAudit.mc.options.guiScale().get() == VisualEditorAudit.originalGuiScale,
                     VisualEditorAudit.mc.options.guiScale().get()
                  );
                  r.check(
                     "language restored to original locale",
                     VisualEditorAudit.originalLanguageCode.equals(VisualEditorAudit.mc.options.languageCode),
                     VisualEditorAudit.mc.options.languageCode
                  );
                  return r;
               }
            }
         } else {
            return null;
         }
      }
   }

   private static final class DragTask extends VisualEditorAudit.Task {
      final boolean reject;
      final String mode;
      VisualEditorAudit.State before;
      VisualEditorAudit.State after;
      Map<String, Object> bufferBefore;
      Map<String, Object> bufferAfter;
      VisualEditorAudit.Slot target;
      Rect2i targetArea;
      String itemId;
      String query;
      VisualEditorAudit.WidgetInfo dragStartWidget;
      int wait;
      double sx;
      double sy;
      double tx;
      double ty;
      String beforeReleaseSource;
      int releaseTick;
      boolean jeiListVisibleAtPick;
      Map<String, Object> deviceTargetInfo;
      List<VisualEditorAudit.Slot> protectedOther;
      int scrollProbes;
      boolean deviceSelected;

      DragTask(String id, String mode) {
         super(id, switch (mode) {
            case "composite" -> "Real JEI drag onto protected composite selector field: reject, source/slots/input buffer/undo stack unchanged";
            case "device" -> "Real JEI drag onto device label region: reject, source/slots/input buffer/undo stack unchanged";
            case "fluid" -> "Real JEI fluid ingredient drag onto item resource field: reject, source/slots/input buffer/undo stack unchanged";
            case "legal1" -> "Real JEI drag from visible item list to first legal item field changes only that field and renders the actual item id";
            default -> "Real JEI drag to second legal item field changes only that field; comments and other bytes stay intact";
         }, 1600);
         this.itemId = "minecraft:iron_ingot";
         this.query = VisualEditorAudit.jeiQuery("minecraft:iron_ingot");
         this.beforeReleaseSource = "";
         this.releaseTick = -1;
         this.mode = mode;
         this.reject = !mode.equals("legal1") && !mode.equals("legal2");
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase != 0) {
            if (this.phase == 1) {
               this.note = "waiting JEI filter render and locating real ingredient entry for " + this.itemId;
               this.wait++;
               if (this.wait < 28) {
                  return null;
               } else if (!VisualEditorAudit.isVisualScreen(VisualEditorAudit.mc.screen)) {
                  return VisualEditorAudit.Result.fail(
                     "FactoryVisualScreen lost during JEI lookup; current="
                        + (VisualEditorAudit.mc.screen == null ? "null" : VisualEditorAudit.mc.screen.getClass().getName())
                  );
               } else {
                  double[] src = this.mode.equals("fluid")
                     ? ViewerIdInput.find(VisualEditorAudit.mc, "jei", VisualEditorAudit.guiRectForSearch(VisualEditorAudit.mc.screen), "minecraft:water")
                     : ViewerIdInput.findItem(VisualEditorAudit.mc, "jei", VisualEditorAudit.guiRectForSearch(VisualEditorAudit.mc.screen), this.itemId);
                  if (src == null) {
                     if (this.wait > 160) {
                        VisualEditorAudit.Result r = VisualEditorAudit.Result.fail(
                           "real JEI overlay did not show " + this.itemId + " for query '" + this.query + "' within " + this.wait + " ticks"
                        );
                        r.put("jeiRuntimeReady", IdInsertionJeiObserver.ready());
                        r.put("ghostHandlerCount", IdInsertionJeiObserver.ghostHandlerCount(VisualEditorAudit.mc));
                        return r;
                     } else {
                        return null;
                     }
                  } else {
                     this.sx = src[0];
                     this.sy = src[1];
                     this.jeiListVisibleAtPick = IdInsertionJeiObserver.isListDisplayed();
                     this.phase = 2;
                     this.wait = 0;
                     return null;
                  }
               }
            } else if (this.phase == 2) {
               this.note = "waiting screenshot before JEI press";
               if (!VisualEditorAudit.snap(this.id + "-before")) {
                  return null;
               } else {
                  this.note = "native JEI mouse press at source";
                  NativeIdInput.press(VisualEditorAudit.mc, this.sx, this.sy, 0);
                  this.phase = 3;
                  this.wait = 0;
                  return null;
               }
            } else if (this.phase == 3) {
               this.note = "native JEI drag midpoint";
               if (++this.wait < 3) {
                  return null;
               } else {
                  double mx = this.sx + (this.tx - this.sx) * 0.5;
                  double my = this.sy + (this.ty - this.sy) * 0.5;
                  NativeIdInput.drag(VisualEditorAudit.mc, mx, my, 0, (this.tx - this.sx) * 0.5, (this.ty - this.sy) * 0.5);
                  this.phase = 4;
                  this.wait = 0;
                  return null;
               }
            } else if (this.phase == 4) {
               this.note = "native JEI drag to target";
               if (++this.wait < 3) {
                  return null;
               } else {
                  NativeIdInput.drag(VisualEditorAudit.mc, this.tx, this.ty, 0, (this.tx - this.sx) * 0.5, (this.ty - this.sy) * 0.5);
                  this.phase = 5;
                  this.wait = 0;
                  return null;
               }
            } else if (this.phase == 5) {
               this.note = "waiting drag screenshot before mouse release";
               if (!VisualEditorAudit.snap(this.id + "-drag")) {
                  return null;
               } else {
                  this.beforeReleaseSource = VisualEditorAudit.readVisualSource();
                  NativeIdInput.release(VisualEditorAudit.mc, this.tx, this.ty, 0);
                  this.releaseTick = VisualEditorAudit.globalTick;
                  this.phase = 6;
                  this.wait = 0;
                  return null;
               }
            } else {
               this.note = "waiting post-release state";
               this.wait++;
               if (this.wait < 15) {
                  return null;
               } else {
                  this.after = VisualEditorAudit.captureState();
                  if (!this.reject && this.after.source.equals(this.before.source) && this.wait < 45) {
                     return null;
                  } else {
                     this.bufferAfter = VisualEditorAudit.inputBufferState(VisualEditorAudit.mc.screen);
                     return !VisualEditorAudit.snap(this.id + "-after") ? null : this.evaluate();
                  }
               }
            }
         } else {
            this.note = "preparing " + this.mode + " drag state and target";
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (age < 4) {
               return null;
            } else if (this.scrollProbes == 0) {
               VisualEditorAudit.resetWorkspaceScrollToTop();
               this.scrollProbes = 1;
               return null;
            } else if (this.mode.equals("device") && !this.deviceSelected) {
               this.deviceSelected = true;
               VisualEditorAudit.State s0 = VisualEditorAudit.captureState();
               List<VisualEditorAudit.Slot> ed = VisualEditorAudit.editableSlots(s0);
               if (!ed.isEmpty()) {
                  try {
                     VisualEditorAudit.call(VisualEditorAudit.mc.screen, "selectNode", new Class[]{String.class}, ed.get(0).nodeId);
                  } catch (Throwable var11) {
                  }
               }

               return null;
            } else {
               VisualEditorAudit.State preScroll = VisualEditorAudit.captureState();
               VisualEditorAudit.Slot preTarget = null;
               if (this.mode.equals("composite")) {
                  preTarget = VisualEditorAudit.chooseProtectedSlot(preScroll, "composite");
               } else if (this.mode.equals("legal1") || this.mode.equals("legal2") || this.mode.equals("fluid")) {
                  List<VisualEditorAudit.Slot> preEditable = VisualEditorAudit.editableSlots(preScroll);
                  int wanted = this.mode.equals("legal2") ? 1 : 0;
                  if (preEditable.size() > wanted) {
                     preTarget = preEditable.get(wanted);
                  }
               }

               if (preTarget != null && !VisualEditorAudit.slotFullyOnScreen(preTarget)) {
                  if (this.scrollProbes++ < 110) {
                     VisualEditorAudit.wheelWorkspace(1.0);
                     return null;
                  } else {
                     VisualEditorAudit.Result r = VisualEditorAudit.Result.fail(
                        "target field could not be scrolled into the visible workspace: "
                           + preTarget.key
                           + " selector="
                           + preTarget.selector
                           + " area="
                           + VisualEditorAudit.rectMap(preTarget.area)
                     );
                     r.put("familySummary", VisualEditorAudit.familySummary(preScroll));
                     r.put("wheelDebug", VisualEditorAudit.debugWorkspaceWheel(VisualEditorAudit.mc.screen));
                     return r;
                  }
               } else {
                  this.before = VisualEditorAudit.captureState();
                  VisualEditorAudit.refreshApiSnapshot();
                  this.bufferBefore = VisualEditorAudit.inputBufferState(VisualEditorAudit.mc.screen);
                  if (this.mode.equals("device")) {
                     VisualEditorAudit.HitTarget device = VisualEditorAudit.findDeviceLabelTarget(VisualEditorAudit.mc.screen);
                     this.target = null;
                     this.targetArea = VisualEditorAudit.propertyRect("ae2lf.probe.visualDeviceLabelArea");
                     if (device != null && this.targetArea == null) {
                        this.targetArea = device.area;
                        this.deviceTargetInfo = device.info;
                     }

                     this.itemId = "minecraft:iron_ingot";
                     this.query = VisualEditorAudit.jeiQuery("minecraft:iron_ingot");
                     if (this.targetArea == null) {
                        VisualEditorAudit.Result r = VisualEditorAudit.Result.fail(
                           "no device-label text/dropdown hit found in FactoryVisualScreen.fieldHits and ae2lf.probe.visualDeviceLabelArea is unset"
                        );
                        r.put("deviceDebug", VisualEditorAudit.debugInspectorBoxes(VisualEditorAudit.mc.screen));
                        r.put("slotsBefore", this.before.slots.stream().map(s -> s.toMap(true)).toList());
                        r.put("familySummary", VisualEditorAudit.familySummary(this.before));
                        r.put("screenApi", VisualEditorAudit.screenApiInfo(VisualEditorAudit.mc.screen));
                        return r;
                     }
                  } else if (this.mode.equals("composite")) {
                     VisualEditorAudit.Slot protectedSlot = VisualEditorAudit.chooseProtectedSlot(this.before, "composite");
                     this.targetArea = VisualEditorAudit.propertyRect("ae2lf.probe.visualProtectedArea");
                     if (protectedSlot != null && this.targetArea == null) {
                        this.targetArea = protectedSlot.area;
                     }

                     this.target = protectedSlot;
                     this.itemId = "minecraft:iron_ingot";
                     this.query = VisualEditorAudit.jeiQuery("minecraft:iron_ingot");
                     if (this.targetArea == null) {
                        VisualEditorAudit.Result r = VisualEditorAudit.Result.fail(
                           "no protected composite/recipe-parameter field in resourceSlots() and ae2lf.probe.visualProtectedArea is unset"
                        );
                        r.put("slotsBefore", this.before.slots.stream().map(s -> s.toMap(true)).toList());
                        r.put("familySummary", VisualEditorAudit.familySummary(this.before));
                        return r;
                     }
                  } else if (this.mode.equals("fluid")) {
                     List<VisualEditorAudit.Slot> editable = VisualEditorAudit.editableSlots(this.before);
                     if (editable.isEmpty()) {
                        VisualEditorAudit.Result r = VisualEditorAudit.Result.fail(
                           "no editable item field with acceptsItemDrop=true and resolvable bounds for fluid rejection"
                        );
                        r.put("slotsBefore", this.before.slots.stream().map(s -> s.toMap(true)).toList());
                        return r;
                     }

                     this.target = editable.get(0);
                     this.targetArea = this.target.area;
                     this.itemId = "minecraft:water";
                     this.query = VisualEditorAudit.jeiQuery("minecraft:water");
                  } else {
                     List<VisualEditorAudit.Slot> editable = VisualEditorAudit.editableSlots(this.before);
                     int wanted = this.mode.equals("legal1") ? 0 : 1;
                     if (editable.size() <= wanted) {
                        VisualEditorAudit.Result r = VisualEditorAudit.Result.fail(
                           "need at least "
                              + (wanted + 1)
                              + " editable resource slots with acceptedItemDrop=true and resolvable screen bounds; found "
                              + editable.size()
                        );
                        r.put("slotsBefore", this.before.slots.stream().map(s -> s.toMap(true)).toList());
                        r.put("widgetCandidates", VisualEditorAudit.widgetCandidatesJson());
                        return r;
                     }

                     this.target = editable.get(wanted);
                     this.targetArea = this.target.area;
                     String[] pool = new String[]{
                        "minecraft:iron_ingot", "minecraft:stone", "minecraft:gold_ingot", "minecraft:diamond", "minecraft:emerald", "minecraft:redstone"
                     };
                     this.itemId = "";

                     for (String candidate : pool) {
                        if (!candidate.equals(this.target.selector.trim()) && !candidate.equals(this.target.currentMember.trim())) {
                           this.itemId = candidate;
                           break;
                        }
                     }

                     if (this.itemId.isEmpty()) {
                        this.itemId = "minecraft:diamond";
                     }

                     this.query = VisualEditorAudit.jeiQuery(this.itemId);
                  }

                  this.tx = this.targetArea.getX() + this.targetArea.getWidth() / 2.0;
                  this.ty = this.targetArea.getY() + this.targetArea.getHeight() / 2.0;
                  ViewerIdInput.search("jei", this.query);
                  this.phase = 1;
                  this.wait = 0;
                  return null;
               }
            }
         }
      }

      private VisualEditorAudit.Result evaluate() throws Exception {
         VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
         Map<String, Object> span = VisualEditorAudit.diffMap(this.before.source, this.after.source);
         r.put("mode", this.mode);
         r.put("draggedItemId", this.itemId);
         r.put("searchQuery", this.query);
         r.put("jeiRuntimeReady", IdInsertionJeiObserver.ready());
         r.put("jeiListDisplayedAtPick", this.jeiListVisibleAtPick);
         r.put("ghostHandlerCount", IdInsertionJeiObserver.ghostHandlerCount(VisualEditorAudit.mc));
         r.put("sourcePoint", Map.of("x", this.sx, "y", this.sy));
         r.put("targetPoint", Map.of("x", this.tx, "y", this.ty));
         r.put("targetArea", VisualEditorAudit.rectMap(this.targetArea));
         r.put("panelArea", VisualEditorAudit.rectMap(VisualEditorAudit.visualPanelRect(VisualEditorAudit.mc.screen)));
         r.put("deviceTargetInfo", this.deviceTargetInfo);
         r.put("targetSlot", this.target == null ? null : this.target.toMap(true));
         r.put("releaseTick", this.releaseTick);
         r.put("ticksAfterRelease", this.wait);
         r.put("sourceBeforeSha256", VisualEditorAudit.sha256(this.before.source));
         r.put("sourceAfterSha256", VisualEditorAudit.sha256(this.after.source));
         r.put("sourceLengthBefore", this.before.source.length());
         r.put("sourceLengthAfter", this.after.source.length());
         r.put("sourceDiff", span);
         r.put("sourceBeforeReleaseUnchanged", this.beforeReleaseSource.equals(this.before.source));
         r.put("slotsBefore", this.before.slots.stream().map(s -> s.toMap(true)).toList());
         r.put("slotsAfter", this.after.slots.stream().map(s -> s.toMap(true)).toList());
         r.put("renderedStacksBefore", this.before.stacks);
         r.put("renderedStacksAfter", this.after.stacks);
         r.put("undoStateBefore", this.before.undo);
         r.put("undoStateAfter", this.after.undo);
         r.put("inputBufferBefore", this.bufferBefore);
         r.put("inputBufferAfter", this.bufferAfter);
         r.put("visualStatusAfter", this.after.status);
         r.check(
            "native press/drag/drag/release sequence completed",
            this.releaseTick > 0 && VisualEditorAudit.globalTick >= this.releaseTick,
            "releaseTick=" + this.releaseTick
         );
         r.check(
            "visual source did not change before mouse release",
            this.beforeReleaseSource.equals(this.before.source),
            "sha beforeRelease=" + VisualEditorAudit.sha256(this.beforeReleaseSource)
         );
         if (this.reject) {
            r.check("actual JEI list was displayed when the ingredient was picked", this.jeiListVisibleAtPick, this.jeiListVisibleAtPick);
            r.check("rejected drop leaves visual source byte-identical", this.after.source.equals(this.before.source), "diff=" + span);
            r.check(
               "rejected drop leaves all resource fields unchanged (preview carousel excluded)",
               VisualEditorAudit.stableSlotFingerprints(this.after.slots).equals(VisualEditorAudit.stableSlotFingerprints(this.before.slots)),
               "changed=" + VisualEditorAudit.changedStableKeys(this.before.slots, this.after.slots)
            );
            r.check(
               "rejected drop leaves rendered ItemStacks unchanged",
               String.valueOf(this.before.stacks).equals(String.valueOf(this.after.stacks)),
               "stacksAfter=" + this.after.stacks
            );
            r.check(
               "rejected drop leaves carried/input buffer and drag state unchanged (hover tooltips excluded)",
               VisualEditorAudit.bufferForComparison(this.bufferBefore).equals(VisualEditorAudit.bufferForComparison(this.bufferAfter)),
               "before=" + this.bufferBefore + " after=" + this.bufferAfter
            );
            if (this.before.undo.isEmpty() && this.after.undo.isEmpty()) {
               r.put("undoStackObservation", "no reflective undo field/getter exposed; probing undoVisual() at clean baseline");
            } else {
               r.check(
                  "undo stack observable state unchanged by rejected drop",
                  this.before.undo.equals(this.after.undo),
                  "before=" + this.before.undo + " after=" + this.after.undo
               );
            }

            Object returned = VisualEditorAudit.call(VisualEditorAudit.requireVisual(), "undoVisual", new Class[0]);
            String afterProbe = VisualEditorAudit.readVisualSource();
            boolean undoFalse = Boolean.FALSE.equals(returned);
            r.put("undoVisualProbeReturned", returned);
            r.put("sourceAfterUndoProbeSha256", VisualEditorAudit.sha256(afterProbe));
            r.check(
               "undo stack had no entry from rejected drop (undoVisual() returned false and text unchanged)",
               undoFalse && afterProbe.equals(this.before.source),
               "returned=" + returned + " textChanged=" + !afterProbe.equals(this.before.source)
            );
         } else {
            r.check("actual JEI item list was displayed when the entry was picked", this.jeiListVisibleAtPick, this.jeiListVisibleAtPick);
            r.check("text changed only on/after mouse release", !this.after.source.equals(this.before.source), "diff=" + span);
            String removed = String.valueOf(span.get("removed"));
            String inserted = String.valueOf(span.get("inserted"));
            VisualEditorAudit.Slot targetAfter = this.target.index < this.after.slots.size()
               ? this.after.slots.get(this.target.index)
               : VisualEditorAudit.findSlotByKey(this.after.slots, this.target.key);
            if (targetAfter != null && !targetAfter.key.equals(this.target.key)) {
               targetAfter = VisualEditorAudit.findSlotByKey(this.after.slots, this.target.key);
            }

            r.put("targetSlotAfter", targetAfter == null ? null : targetAfter.toMap(true));
            String afterToken = targetAfter == null
               ? ""
               : (VisualEditorAudit.nonEmpty(targetAfter.selector) ? targetAfter.selector : targetAfter.currentMember);
            boolean removedMatches = !removed.isEmpty()
               && (
                  removed.equals(this.target.selector.trim())
                     || removed.equals(this.target.currentMember.trim())
                     || this.target.selector.trim().endsWith(removed)
                     || this.target.currentMember.trim().endsWith(removed)
               );
            boolean insertedMatches = !inserted.isEmpty()
               && (inserted.equals(afterToken.trim()) || inserted.equals(this.itemId) || afterToken.endsWith(inserted) || this.itemId.endsWith(inserted));
            r.check(
               "source change is a single contiguous token replacement",
               removedMatches && insertedMatches,
               "removed='" + removed + "' inserted='" + inserted + "' oldSelector='" + this.target.selector + "' newToken='" + afterToken + "'"
            );
            r.check(
               "newline/comment layout line count unchanged",
               VisualEditorAudit.count(this.before.source, '\n') == VisualEditorAudit.count(this.after.source, '\n'),
               "linesBefore=" + VisualEditorAudit.count(this.before.source, '\n') + " linesAfter=" + VisualEditorAudit.count(this.after.source, '\n')
            );
            r.check(
               "comments preserved verbatim around single span",
               this.after.source.contains("# VisualEditorAudit 基线")
                  && this.after.source.contains("# 行尾注释：铁锭")
                  && this.after.source.contains("# 资源族与特殊选择器")
                  && span.size() > 0,
               "singleSpan=" + span
            );
            r.check(
               "other resource fields untouched (preview carousel excluded)",
               VisualEditorAudit.stableSlotFingerprintsExcept(this.after.slots, this.target.index)
                  .equals(VisualEditorAudit.stableSlotFingerprintsExcept(this.before.slots, this.target.index)),
               "changed=" + VisualEditorAudit.changedStableKeysExcept(this.before.slots, this.after.slots, this.target.index)
            );
            r.check(
               "target slot changed",
               targetAfter != null && VisualEditorAudit.slotChanged(this.target, targetAfter),
               targetAfter == null
                  ? "missing target slot"
                  : "before=" + this.target.selector + "/" + this.target.currentMember + " after=" + targetAfter.selector + "/" + targetAfter.currentMember
            );
            r.check("dragged item id is a registered Minecraft item", VisualEditorAudit.itemRegistered(this.itemId), this.itemId);
            String rendered = targetAfter == null ? null : VisualEditorAudit.findRenderedStackForSlot(this.after, targetAfter);
            r.put("renderedItemIdForTarget", rendered);
            r.put(
               "itemStackEvidenceSource",
               targetAfter != null && VisualEditorAudit.nonEmpty(targetAfter.renderedItemId)
                  ? "resourceSlots element ItemStack"
                  : "screen fields/slot stack accessors"
            );
            r.check(
               "native Minecraft ItemStack rendered for target equals dragged item id",
               this.itemId.equals(rendered),
               "rendered="
                  + rendered
                  + " expected="
                  + this.itemId
                  + " screenStacks="
                  + this.after.stacks
                  + " slotStackAccessorPresent="
                  + (targetAfter != null && targetAfter.stackAccessorPresent)
            );
            if (this.mode.equals("legal2")) {
               VisualEditorAudit.lastEditedSource = this.after.source;
            }
         }

         return r;
      }
   }

   private static final class ExpressionEditorTask extends VisualEditorAudit.Task {
      String nodeId = "";
      String path = "";
      String baseline = "";
      String originalExpr = "";
      String wrappedExpr = "";
      String undoExpr = "";
      String redoExpr = "";
      final List<String> exprSlotSelectors = new ArrayList<>();
      final List<String> visibleExprSlotSelectors = new ArrayList<>();
      String exprStateJson = "";
      String afterSource = "";
      String afterStatus = "";
      String restoredSource = "";
      boolean opened;
      int settle;

      ExpressionEditorTask() {
         super(
            "expression-editor-nested-logic",
            "Open nested if/while condition builder, wrap NOT, undo/redo in builder, confirm only the condition span, then undo restores source verbatim",
            1100
         );
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (age < 4) {
               return null;
            } else {
               this.baseline = VisualEditorAudit.captureState().source;
               String[] target = VisualEditorAudit.findRichNativeConditionNode();
               if (target == null) {
                  return VisualEditorAudit.Result.fail("no nested native if/while condition with and/or/not found in visual document");
               } else {
                  this.nodeId = target[0];
                  this.path = target[1];
                  this.opened = Boolean.TRUE
                     .equals(
                        VisualEditorAudit.call(
                           VisualEditorAudit.mc.screen, "openExpressionEditor", new Class[]{String.class, String.class}, this.nodeId, this.path
                        )
                     );
                  if (!this.opened) {
                     return VisualEditorAudit.Result.fail(
                        "openExpressionEditor returned false for "
                           + this.nodeId
                           + "/"
                           + this.path
                           + "; status="
                           + VisualEditorAudit.stringOf(VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "visualStatus"))
                     );
                  } else {
                     this.settle = 0;
                     this.phase = 1;
                     return null;
                  }
               }
            }
         } else if (this.phase == 1) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 8) {
               return null;
            } else {
               Object open = VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "expressionOpen", "visualExpressionOpen");
               if (!Boolean.TRUE.equals(open)) {
                  return VisualEditorAudit.Result.fail("condition editor did not stay open after opening " + this.nodeId + "/" + this.path);
               } else {
                  this.originalExpr = VisualEditorAudit.stringOf(VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "expressionEmittedText"));
                  this.exprStateJson = VisualEditorAudit.stringOf(
                     VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "expressionState", "expressionStateJson")
                  );

                  for (VisualEditorAudit.Slot s : VisualEditorAudit.captureState().slots) {
                     String mk = s.key == null ? "" : s.key;
                     String mp = s.path == null ? "" : s.path;
                     if ((
                           mk.contains("condition")
                              || mk.contains("cond[")
                              || mk.contains("root")
                              || mp.contains("condition")
                              || mp.contains("cond[")
                              || mp.contains("root")
                        )
                        && VisualEditorAudit.nonEmpty(s.selector)) {
                        this.exprSlotSelectors.add(s.selector);
                        if (s.area != null && s.area.getWidth() > 0 && s.area.getHeight() > 0) {
                           this.visibleExprSlotSelectors.add(s.selector);
                        }
                     }
                  }

                  if (!VisualEditorAudit.snap("expression-nested-open")) {
                     return null;
                  } else {
                     this.phase = 2;
                     return null;
                  }
               }
            }
         } else if (this.phase == 2) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else {
               try {
                  VisualEditorAudit.call(VisualEditorAudit.mc.screen, "expressionSelect", new Class[]{String.class}, "root");
               } catch (Throwable var9) {
               }

               boolean wrapped = Boolean.TRUE.equals(VisualEditorAudit.call(VisualEditorAudit.mc.screen, "expressionWrap", new Class[]{String.class}, "not"));
               if (!wrapped) {
                  return VisualEditorAudit.Result.fail(
                     "expressionWrap(not) returned false; state="
                        + VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "expressionState", "expressionStateJson")
                  );
               } else {
                  this.settle = 0;
                  this.phase = 3;
                  return null;
               }
            }
         } else if (this.phase == 3) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 5) {
               return null;
            } else {
               this.wrappedExpr = VisualEditorAudit.stringOf(VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "expressionEmittedText"));
               if (!VisualEditorAudit.snap("expression-wrap-not")) {
                  return null;
               } else {
                  this.phase = 4;
                  return null;
               }
            }
         } else if (this.phase == 4) {
            boolean undone = Boolean.TRUE.equals(VisualEditorAudit.call(VisualEditorAudit.mc.screen, "expressionUndo", new Class[0]));
            if (!undone) {
               return VisualEditorAudit.Result.fail(
                  "expressionUndo(not wrap) returned false; state="
                     + VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "expressionState", "expressionStateJson")
               );
            } else {
               this.settle = 0;
               this.phase = 5;
               return null;
            }
         } else if (this.phase == 5) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 5) {
               return null;
            } else {
               this.undoExpr = VisualEditorAudit.stringOf(VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "expressionEmittedText"));
               boolean redone = Boolean.TRUE.equals(VisualEditorAudit.call(VisualEditorAudit.mc.screen, "expressionRedo", new Class[0]));
               if (!redone) {
                  return VisualEditorAudit.Result.fail(
                     "expressionRedo returned false; state="
                        + VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "expressionState", "expressionStateJson")
                  );
               } else {
                  this.settle = 0;
                  this.phase = 6;
                  return null;
               }
            }
         } else if (this.phase == 6) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 5) {
               return null;
            } else {
               this.redoExpr = VisualEditorAudit.stringOf(VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "expressionEmittedText"));
               if (!VisualEditorAudit.snap("expression-redo-not")) {
                  return null;
               } else {
                  boolean confirmed = Boolean.TRUE.equals(VisualEditorAudit.call(VisualEditorAudit.mc.screen, "expressionConfirm", new Class[0]));
                  if (!confirmed) {
                     return VisualEditorAudit.Result.fail(
                        "expressionConfirm returned false; state="
                           + VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "expressionState", "expressionStateJson")
                     );
                  } else {
                     this.settle = 0;
                     this.phase = 7;
                     return null;
                  }
               }
            }
         } else if (this.phase == 7) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 10) {
               return null;
            } else {
               VisualEditorAudit.State after = VisualEditorAudit.captureState();
               this.afterSource = after.source;
               this.afterStatus = after.status;
               if (!VisualEditorAudit.snap("expression-confirmed")) {
                  return null;
               } else {
                  boolean undone = Boolean.TRUE.equals(VisualEditorAudit.call(VisualEditorAudit.mc.screen, "undoVisual", new Class[0]));
                  if (!undone) {
                     return VisualEditorAudit.Result.fail("undoVisual after condition confirm returned false");
                  } else {
                     this.settle = 0;
                     this.phase = 8;
                     return null;
                  }
               }
            }
         } else if (this.phase != 8) {
            return null;
         } else if (!VisualEditorAudit.ensureVisualTick()) {
            return null;
         } else if (++this.settle < 8) {
            return null;
         } else {
            VisualEditorAudit.State restored = VisualEditorAudit.captureState();
            this.restoredSource = restored.source;
            if (!VisualEditorAudit.snap("expression-undo-restored")) {
               return null;
            } else {
               VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
               r.put("conditionNodeId", this.nodeId);
               r.put("conditionPath", this.path);
               r.put("originalExpression", this.originalExpr);
               r.put("wrappedExpression", this.wrappedExpr);
               r.put("expressionAfterBuilderUndo", this.undoExpr);
               r.put("expressionAfterBuilderRedo", this.redoExpr);
               r.put("sourceBeforeSha256", VisualEditorAudit.sha256(this.baseline));
               r.put("sourceAfterSha256", VisualEditorAudit.sha256(this.afterSource));
               r.put("sourceRestoredSha256", VisualEditorAudit.sha256(this.restoredSource));
               r.put("statusAfterConfirm", this.afterStatus);
               r.put("expressionState", this.exprStateJson.length() > 1800 ? this.exprStateJson.substring(0, 1800) : this.exprStateJson);
               r.put("expressionLeafSelectors", this.exprSlotSelectors);
               r.put("visibleExpressionLeafSelectors", this.visibleExprSlotSelectors);
               r.check(
                  "condition block editor opens for a real nested condition",
                  this.opened && !this.originalExpr.isEmpty(),
                  "node=" + this.nodeId + "/" + this.path + " original=" + this.originalExpr
               );
               boolean hasVisibleCountLeaf = this.visibleExprSlotSelectors.stream().anyMatch(x -> x.contains("minecraft:iron_ingot"));
               boolean hasSecondHasLeaf = this.exprSlotSelectors.stream().anyMatch(x -> x.contains("#c:ingots"));
               r.check(
                  "comparison/has operands expose real resource slots; at least the visible count leaf is rendered",
                  hasVisibleCountLeaf && hasSecondHasLeaf,
                  "visible=" + this.visibleExprSlotSelectors + " all=" + this.exprSlotSelectors
               );
               r.check(
                  "expression state carries the open nested tree",
                  this.exprStateJson.contains("\"open\":true") && this.exprStateJson.contains("\"tree\""),
                  "len=" + this.exprStateJson.length()
               );
               r.check(
                  "emitted condition keeps both comparison sides, numeric value and has resource operands",
                  this.originalExpr.contains("minecraft:iron_ingot")
                     && this.originalExpr.contains("#c:ingots")
                     && this.originalExpr.matches("(?s).*[<>=]+\\s*\\d.*"),
                  this.originalExpr
               );
               r.check(
                  "wrap NOT adds a real unary boolean block in the editor",
                  !this.wrappedExpr.equals(this.originalExpr) && this.wrappedExpr.toLowerCase(Locale.ROOT).contains("not"),
                  "wrapped=" + this.wrappedExpr
               );
               r.check(
                  "builder undo restores the original emitted expression",
                  this.undoExpr.equals(this.originalExpr),
                  "undo=" + this.undoExpr + " original=" + this.originalExpr
               );
               r.check(
                  "builder redo reapplies the wrapped expression",
                  this.redoExpr.equals(this.wrappedExpr),
                  "redo=" + this.redoExpr + " wrapped=" + this.wrappedExpr
               );
               r.check(
                  "confirm replaces the condition as one span and leaves comments/lines intact",
                  !this.afterSource.equals(this.baseline)
                     && this.afterSource.contains("not")
                     && this.afterSource.contains("# VisualEditorAudit 基线")
                     && this.afterSource.contains("# 行尾注释：铁锭")
                     && this.afterSource.contains("# 资源族与特殊选择器")
                     && VisualEditorAudit.count(this.afterSource, '\n') == VisualEditorAudit.count(this.baseline, '\n'),
                  "after=" + this.afterSource.substring(0, Math.min(this.afterSource.length(), 360))
               );
               boolean compileOk = true;
               String compileError = "";

               try {
                  FactoryCompiler.compile(this.afterSource, false);
               } catch (RuntimeException var10) {
                  compileOk = false;
                  compileError = String.valueOf(var10.getMessage());
               }

               r.check("confirmed condition compiles with the real FactoryCompiler", compileOk, compileError);
               r.check(
                  "document undo restores the entire decoded source byte-for-byte",
                  this.restoredSource.equals(this.baseline),
                  "diff=" + VisualEditorAudit.diffMap(this.baseline, this.restoredSource)
               );
               r.put("confirmedCompiles", compileOk);
               r.put("confirmedCompileError", compileError);
               return r;
            }
         }
      }
   }

   private static final class ExpressionViewportTask extends VisualEditorAudit.Task {
      int settle;

      ExpressionViewportTask() {
         super("expression-viewport-scale2", "Switch to 960x540 physical window with guiScale=2 before opening the condition builder", 400);
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else {
               try {
                  VisualEditorAudit.mc.getWindow().setWindowed(960, 540);
               } catch (Throwable var3) {
               }

               VisualEditorAudit.mc.options.guiScale().set(2);
               VisualEditorAudit.resizeUi();
               this.settle = 0;
               this.phase = 1;
               return null;
            }
         } else if (this.phase == 1) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 16) {
               return null;
            } else {
               try {
                  VisualEditorAudit.call(VisualEditorAudit.mc.screen, "selectNode", new Class[]{String.class}, null);
               } catch (Throwable var4) {
               }

               this.settle = 0;
               this.phase = 2;
               return null;
            }
         } else if (!VisualEditorAudit.ensureVisualTick()) {
            return null;
         } else if (++this.settle < 6) {
            return null;
         } else if (!VisualEditorAudit.snap("visual-expression-scale2")) {
            return null;
         } else {
            VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
            r.put("window", VisualEditorAudit.windowInfo());
            r.put("visualPanelArea", VisualEditorAudit.rectMap(VisualEditorAudit.visualPanelRect(VisualEditorAudit.mc.screen)));
            r.check(
               "real guiScale=2 selected for expression viewport",
               (Integer)VisualEditorAudit.mc.options.guiScale().get() == 2,
               String.valueOf(VisualEditorAudit.mc.options.guiScale().get())
            );
            r.check(
               "960x540 window yields 480x270 logical canvas",
               VisualEditorAudit.mc.screen != null && VisualEditorAudit.mc.screen.width == 480 && VisualEditorAudit.mc.screen.height == 270,
               VisualEditorAudit.mc.screen == null ? "null" : VisualEditorAudit.mc.screen.width + "x" + VisualEditorAudit.mc.screen.height
            );
            return r;
         }
      }
   }

   private static final class ExpressionZhShotTask extends VisualEditorAudit.Task {
      CompletableFuture<?> langReload;
      String baseline = "";
      String nodeId = "";
      String path = "";
      int settle;

      ExpressionZhShotTask() {
         super(
            "expression-zh_cn-screenshot",
            "Open nested condition builder under zh_cn, take real snapshot, cancel without source change and restore original language",
            900
         );
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (age < 4) {
               return null;
            } else {
               this.baseline = VisualEditorAudit.readVisualSource();
               VisualEditorAudit.mc.getLanguageManager().setSelected("zh_cn");
               VisualEditorAudit.mc.options.languageCode = "zh_cn";
               this.langReload = VisualEditorAudit.mc.reloadResourcePacks();
               this.settle = 0;
               this.phase = 1;
               return null;
            }
         } else if (this.phase == 1) {
            this.note = "waiting zh_cn reload for condition builder snapshot";
            if (VisualEditorAudit.mc.getOverlay() == null && (this.langReload == null || this.langReload.isDone())) {
               if (++this.settle < 10) {
                  return null;
               } else {
                  String[] target = VisualEditorAudit.findRichNativeConditionNode();
                  if (target == null) {
                     return VisualEditorAudit.Result.fail("no rich nested native condition found for zh_cn expression snapshot");
                  } else {
                     this.nodeId = target[0];
                     this.path = target[1];
                     boolean ok = Boolean.TRUE
                        .equals(
                           VisualEditorAudit.call(
                              VisualEditorAudit.mc.screen, "openExpressionEditor", new Class[]{String.class, String.class}, this.nodeId, this.path
                           )
                        );
                     if (!ok) {
                        return VisualEditorAudit.Result.fail("openExpressionEditor failed under zh_cn for " + this.nodeId + "/" + this.path);
                     } else {
                        this.settle = 0;
                        this.phase = 2;
                        return null;
                     }
                  }
               }
            } else {
               return null;
            }
         } else if (this.phase == 2) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 10) {
               return null;
            } else {
               boolean open = Boolean.TRUE.equals(VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "expressionOpen", "visualExpressionOpen"));
               if (!open) {
                  return VisualEditorAudit.Result.fail("expression editor not open for zh_cn snapshot");
               } else if (!VisualEditorAudit.snap("expression-zh_cn")) {
                  return null;
               } else {
                  try {
                     VisualEditorAudit.call(VisualEditorAudit.mc.screen, "expressionCancel", new Class[0]);
                  } catch (Throwable var4) {
                  }

                  this.settle = 0;
                  this.phase = 3;
                  return null;
               }
            }
         } else if (this.phase == 3) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 3) {
               return null;
            } else {
               String restore = VisualEditorAudit.originalLanguageCode.isEmpty() ? "en_us" : VisualEditorAudit.originalLanguageCode;
               VisualEditorAudit.mc.getLanguageManager().setSelected(restore);
               VisualEditorAudit.mc.options.languageCode = restore;
               this.langReload = VisualEditorAudit.mc.reloadResourcePacks();
               this.settle = 0;
               this.phase = 4;
               return null;
            }
         } else {
            this.note = "waiting restored language after zh_cn condition snapshot";
            if (VisualEditorAudit.mc.getOverlay() == null && (this.langReload == null || this.langReload.isDone())) {
               if (++this.settle < 8) {
                  return null;
               } else {
                  VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
                  r.put("nodeId", this.nodeId);
                  r.put("path", this.path);
                  r.put("restoredLanguage", VisualEditorAudit.mc.options.languageCode);
                  r.check(
                     "zh_cn nested condition snapshot captured from real screen and cancel preserved source",
                     VisualEditorAudit.readVisualSource().equals(this.baseline),
                     VisualEditorAudit.diffMap(this.baseline, VisualEditorAudit.readVisualSource())
                  );
                  r.check(
                     "original language restored after zh_cn expression capture",
                     (VisualEditorAudit.originalLanguageCode.isEmpty() ? "en_us" : VisualEditorAudit.originalLanguageCode)
                        .equals(VisualEditorAudit.mc.options.languageCode),
                     VisualEditorAudit.mc.options.languageCode
                  );
                  return r;
               }
            } else {
               return null;
            }
         }
      }
   }

   private static final class FamilyRotationTask extends VisualEditorAudit.Task {
      VisualEditorAudit.Slot target;
      Rect2i preview;
      String memberA = "";
      String memberB = "";
      String memberC = "";
      long timeA;
      long timeB;
      long timeC;
      boolean requestedB;
      boolean haveB;
      boolean requestedC;
      boolean haveC;
      int ticksA;
      int ticksB;
      int ticksC;
      final List<String> sequence = new ArrayList<>();
      final List<Map<String, Object>> frames = new ArrayList<>();
      final long timeoutMs = Long.getLong("ae2lf.probe.visualFamilyTimeoutMs", 20000L);
      int scrollProbes;
      int neutralSettle;

      FamilyRotationTask() {
         super(
            "family-multi-member-rotation",
            "Known multi-member family: pointer away from slots, capture two real frames >=2.5s apart and confirm current member id changes",
            1400
         );
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (age < 4) {
               return null;
            } else if (this.scrollProbes == 0) {
               try {
                  VisualEditorAudit.call(VisualEditorAudit.mc.screen, "selectNode", new Class[]{String.class}, null);
               } catch (Throwable var9) {
               }

               VisualEditorAudit.resetWorkspaceScrollToTop();
               this.scrollProbes++;
               return null;
            } else {
               VisualEditorAudit.State state = VisualEditorAudit.captureState();
               this.target = VisualEditorAudit.firstFamilySlot(state, 2);
               if (this.target == null) {
                  if (this.scrollProbes++ < 90) {
                     VisualEditorAudit.wheelWorkspace(1.0);
                     return null;
                  } else {
                     VisualEditorAudit.Result r = VisualEditorAudit.Result.fail(
                        "no visible multi-member family slot with resourceSlots().familyMembers.size()>=2 and currentFamilyMember"
                     );
                     r.put("familySummary", VisualEditorAudit.familySummary(state));
                     return r;
                  }
               } else {
                  this.preview = VisualEditorAudit.previewArea(VisualEditorAudit.mc.screen, this.target);
                  if (this.preview == null) {
                     return VisualEditorAudit.Result.fail("no preview/slot area resolved for family hover: " + this.target.key);
                  } else {
                     NativeIdInput.move(VisualEditorAudit.mc, 2.0, 2.0);
                     this.neutralSettle = 0;
                     this.phase = 4;
                     return null;
                  }
               }
            }
         } else if (this.phase == 4) {
            if (++this.neutralSettle < 10) {
               return null;
            } else {
               this.phase = 1;
               return null;
            }
         } else if (this.phase == 1) {
            this.note = "capturing family frame A";
            if (!VisualEditorAudit.snap("family-multi-frame-a")) {
               return null;
            } else {
               VisualEditorAudit.State state = VisualEditorAudit.captureState();
               this.memberA = VisualEditorAudit.currentMemberOf(state.slots, this.target.index, this.target.key);
               if (this.memberA.isEmpty()) {
                  return VisualEditorAudit.Result.fail("currentFamilyMember empty while capturing frame A; slots=" + VisualEditorAudit.familySummary(state));
               } else {
                  this.timeA = System.nanoTime();
                  this.ticksA = VisualEditorAudit.globalTick;
                  this.sequence.add(this.memberA);
                  this.frames.add(this.frameInfo("A", this.memberA, this.timeA, this.ticksA, state));
                  this.phase = 2;
                  return null;
               }
            }
         } else {
            this.note = "observing family rotation while hovering preview";
            VisualEditorAudit.State state = VisualEditorAudit.captureState();
            String current = VisualEditorAudit.currentMemberOf(state.slots, this.target.index, this.target.key);
            if (current.isEmpty()) {
               current = this.memberA;
            }

            if (!this.sequence.get(this.sequence.size() - 1).equals(current)) {
               this.sequence.add(current);
            }

            long elapsedMs = (System.nanoTime() - this.timeA) / 1000000L;
            boolean twoFramesElapsed = elapsedMs >= 2500L && VisualEditorAudit.globalTick - this.ticksA >= 55;
            if (twoFramesElapsed && !this.requestedB) {
               this.requestedB = true;
            }

            if (this.requestedB && !this.haveB) {
               if (!VisualEditorAudit.snap("family-multi-frame-b")) {
                  return null;
               }

               this.haveB = true;
               VisualEditorAudit.State sB = VisualEditorAudit.captureState();
               this.memberB = VisualEditorAudit.currentMemberOf(sB.slots, this.target.index, this.target.key);
               this.timeB = System.nanoTime();
               this.ticksB = VisualEditorAudit.globalTick;
               this.frames.add(this.frameInfo("B", this.memberB, this.timeB, this.ticksB, sB));
               if (!this.memberB.equals(this.memberA)) {
                  return this.finish(true, elapsedMs);
               }
            }

            if (this.haveB && !this.memberB.equals(this.memberA)) {
               return this.finish(true, elapsedMs);
            } else {
               boolean changedAfterB = this.haveB && !current.equals(this.memberB);
               if (changedAfterB && !this.requestedC) {
                  this.requestedC = true;
               }

               if (this.requestedC && !this.haveC) {
                  if (!VisualEditorAudit.snap("family-multi-frame-c")) {
                     return null;
                  } else {
                     this.haveC = true;
                     VisualEditorAudit.State sC = VisualEditorAudit.captureState();
                     this.memberC = VisualEditorAudit.currentMemberOf(sC.slots, this.target.index, this.target.key);
                     this.timeC = System.nanoTime();
                     this.ticksC = VisualEditorAudit.globalTick;
                     this.frames.add(this.frameInfo("C", this.memberC, this.timeC, this.ticksC, sC));
                     return this.finish(!this.memberC.equals(this.memberA), elapsedMs);
                  }
               } else {
                  return elapsedMs > this.timeoutMs ? this.finish(false, elapsedMs) : null;
               }
            }
         }
      }

      private Map<String, Object> frameInfo(String label, String member, long time, int tick, VisualEditorAudit.State state) {
         Map<String, Object> m = new LinkedHashMap<>();
         m.put("frame", label);
         m.put("member", member);
         m.put("elapsedMsFromA", (time - this.timeA) / 1000000L);
         m.put("tick", tick);
         VisualEditorAudit.Slot s = this.target.index < state.slots.size()
            ? state.slots.get(this.target.index)
            : VisualEditorAudit.findSlotByKey(state.slots, this.target.key);
         m.put("renderedItemId", s == null ? null : s.renderedItemId);
         return m;
      }

      private VisualEditorAudit.Result finish(boolean changed, long elapsedMs) throws Exception {
         if (!VisualEditorAudit.snap("family-multi-frame-b")) {
            return null;
         } else {
            VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
            r.put("targetSlot", this.target.toMap(true));
            r.put("previewArea", VisualEditorAudit.rectMap(this.preview));
            r.put("hoverPoint", Map.of("x", this.preview.getX() + this.preview.getWidth() / 2.0, "y", this.preview.getY() + this.preview.getHeight() / 2.0));
            r.put("familyMembers", this.target.familyMembers);
            r.put("frames", this.frames);
            r.put("memberSequence", this.sequence);
            r.put("memberAtFrameA", this.memberA);
            r.put("memberAtFrameB", this.memberB);
            r.put("memberAtFrameC", this.memberC.isEmpty() ? null : this.memberC);
            r.put("elapsedMsAB", (this.timeB - this.timeA) / 1000000L);
            r.put("elapsedMsAC", this.timeC > 0L ? (this.timeC - this.timeA) / 1000000L : null);
            r.put("timeoutMs", this.timeoutMs);
            r.put("finalRenderedItemId", this.frames.isEmpty() ? null : this.frames.get(this.frames.size() - 1).get("renderedItemId"));
            long distinct = this.sequence.stream().distinct().count();
            boolean framesSeparated = this.timeB - this.timeA >= 2500000000L || this.timeC > 0L && this.timeC - this.timeA >= 2500000000L;
            r.check("known multi-member family has at least 2 members", this.target.familyMembers.size() >= 2, "members=" + this.target.familyMembers);
            r.check("hovered preview area exposed", this.preview != null, VisualEditorAudit.rectMap(this.preview));
            r.check(
               "two real frames captured at least 2.5s apart",
               framesSeparated,
               "msAB=" + (this.timeB - this.timeA) / 1000000L + " msAC=" + (this.timeC > 0L ? (this.timeC - this.timeA) / 1000000L : -1L)
            );
            r.check(
               "currentFamilyMember changed across rotation frames/timeline",
               (changed || distinct >= 2L) && distinct >= 2L,
               "sequence=" + this.sequence + " memberA=" + this.memberA + " memberB=" + this.memberB + " memberC=" + this.memberC
            );
            return r;
         }
      }
   }

   private static final class FamilySingleTask extends VisualEditorAudit.Task {
      VisualEditorAudit.Slot target;
      String member = "";
      String memberLater = "";
      long firstTime;
      long secondTime;
      Rect2i preview;
      int scrollProbes;

      FamilySingleTask() {
         super("family-single-member-stable", "Single-member family keeps sole member stable across two real frames >=2.5s apart", 800);
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (age < 4) {
               return null;
            } else if (this.scrollProbes == 0) {
               try {
                  VisualEditorAudit.call(VisualEditorAudit.mc.screen, "selectNode", new Class[]{String.class}, null);
               } catch (Throwable var7) {
               }

               VisualEditorAudit.resetWorkspaceScrollToTop();
               this.scrollProbes++;
               return null;
            } else {
               VisualEditorAudit.State state = VisualEditorAudit.captureState();
               this.target = VisualEditorAudit.firstFamilySlot(state, 1);
               if (this.target == null) {
                  if (this.scrollProbes++ < 90) {
                     VisualEditorAudit.wheelWorkspace(1.0);
                     return null;
                  } else {
                     VisualEditorAudit.Result r = VisualEditorAudit.Result.fail("no visible single-member family slot exposed");
                     r.put("familySummary", VisualEditorAudit.familySummary(state));
                     return r;
                  }
               } else {
                  this.preview = this.target.area;
                  if (this.preview != null) {
                     NativeIdInput.move(
                        VisualEditorAudit.mc, this.preview.getX() + this.preview.getWidth() / 2.0, this.preview.getY() + this.preview.getHeight() / 2.0
                     );
                  }

                  this.phase = 1;
                  return null;
               }
            }
         } else if (this.phase == 1) {
            this.note = "capturing single-member family frame A";
            if (!VisualEditorAudit.snap("family-single-frame-a")) {
               return null;
            } else {
               VisualEditorAudit.State state = VisualEditorAudit.captureState();
               this.member = VisualEditorAudit.currentMemberOf(state.slots, this.target.index, this.target.key);
               this.firstTime = System.nanoTime();
               this.phase = 2;
               return null;
            }
         } else {
            this.note = "waiting >2.5s for single-member second frame";
            long elapsedMs = (System.nanoTime() - this.firstTime) / 1000000L;
            if (elapsedMs < 2600L) {
               return null;
            } else if (!VisualEditorAudit.snap("family-single-frame-b")) {
               return null;
            } else {
               VisualEditorAudit.State state = VisualEditorAudit.captureState();
               this.memberLater = VisualEditorAudit.currentMemberOf(state.slots, this.target.index, this.target.key);
               this.secondTime = System.nanoTime();
               VisualEditorAudit.Slot after = this.target.index < state.slots.size()
                  ? state.slots.get(this.target.index)
                  : VisualEditorAudit.findSlotByKey(state.slots, this.target.key);
               VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
               r.put("targetSlot", this.target.toMap(true));
               r.put("familyMembers", this.target.familyMembers);
               r.put("currentFamilyMemberAtA", this.member);
               r.put("currentFamilyMemberAtB", this.memberLater);
               r.put("elapsedMs", (this.secondTime - this.firstTime) / 1000000L);
               r.put("renderedItemId", after == null ? null : after.renderedItemId);
               r.check("family has exactly one member", this.target.familyMembers.size() == 1, this.target.familyMembers);
               r.check(
                  "current member equals sole family member",
                  this.member.equals(this.target.familyMembers.isEmpty() ? "" : this.target.familyMembers.get(0)) && this.memberLater.equals(this.member),
                  "members=" + this.target.familyMembers + " currentA=" + this.member + " currentB=" + this.memberLater
               );
               if (after != null && after.stackAccessorPresent) {
                  r.check(
                     "rendered member stack matches sole member item",
                     VisualEditorAudit.nonEmpty(after.renderedItemId) && after.renderedItemId.equals(this.member),
                     "rendered=" + after.renderedItemId + " member=" + this.member
                  );
               } else {
                  r.put("renderedStackEvidence", "slot did not expose an ItemStack accessor");
               }

               r.check("two frames separated by >=2.5s", this.secondTime - this.firstTime >= 2500000000L, (this.secondTime - this.firstTime) / 1000000L + " ms");
               return r;
            }
         }
      }
   }

   private static final class FamilySpecialTask extends VisualEditorAudit.Task {
      VisualEditorAudit.State state;

      FamilySpecialTask() {
         super(
            "family-special-empty-unknown-nonitem",
            "Empty/unknown tags and non-item selectors show no family members and no rendered item icon; recipe parameters are covered by negative unit tests outside the recipe-free seed",
            500
         );
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase != 0) {
            return null;
         } else if (!VisualEditorAudit.ensureVisualTick()) {
            return null;
         } else if (age < 4) {
            return null;
         } else {
            this.state = VisualEditorAudit.captureState();
            if (!VisualEditorAudit.snap("family-special-slots")) {
               return null;
            } else {
               VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
               r.put("familySummary", VisualEditorAudit.familySummary(this.state));
               r.put("slots", this.state.slots.stream().map(sx -> sx.toMap(true)).toList());
               r.put("renderedStacks", this.state.stacks);
               List<String> missing = new ArrayList<>();
               List<String> withFamily = new ArrayList<>();
               List<String> withIcon = new ArrayList<>();
               List<Map<String, Object>> covered = new ArrayList<>();

               for (String token : List.of("#ae2lpt:nonexistent", "#ae2lpt:missing_visual_tag", "minecraft:water", "minecraft::fluid/water")) {
                  VisualEditorAudit.Slot s = this.findSlotByToken(this.state.slots, token);
                  if (s == null) {
                     missing.add(token);
                  } else {
                     covered.add(this.specialMap(s));
                     if (!s.familyMembers.isEmpty()) {
                        withFamily.add(token + "->" + s.familyMembers);
                     }

                     if (VisualEditorAudit.nonEmpty(s.renderedItemId)) {
                        withIcon.add(token + "->" + s.renderedItemId);
                     }
                  }
               }

               r.put("coveredSpecialSlots", covered);
               r.put("missingSpecialTokens", missing);
               r.check("required special selectors indexed by resourceSlots()", missing.isEmpty(), "missing=" + missing);
               r.check("empty/unknown/non-item slots expose no family members", withFamily.isEmpty(), "withMembers=" + withFamily);
               r.check("no rendered ItemStack icon for special slots", withIcon.isEmpty(), "withIcon=" + withIcon);

               for (Map<String, Object> m : covered) {
                  VisualEditorAudit.Slot s = null;

                  for (VisualEditorAudit.Slot candidate : this.state.slots) {
                     if (candidate.index == ((Number)m.get("index")).intValue()) {
                        s = candidate;
                     }
                  }

                  if (s != null) {
                     r.check(
                        "special slot " + s.selector + " has no family and no icon",
                        s.familyMembers.isEmpty() && !VisualEditorAudit.nonEmpty(s.renderedItemId),
                        "members=" + s.familyMembers + " rendered=" + s.renderedItemId + " stackAccessorPresent=" + s.stackAccessorPresent
                     );
                  }
               }

               return r;
            }
         }
      }

      private VisualEditorAudit.Slot findSlotByToken(List<VisualEditorAudit.Slot> slots, String token) {
         String needle = token.toLowerCase();

         for (VisualEditorAudit.Slot s : slots) {
            String sel = (s.selector + " " + s.rawState).toLowerCase();
            if (sel.contains(needle)) {
               return s;
            }
         }

         return null;
      }

      private Map<String, Object> specialMap(VisualEditorAudit.Slot s) {
         Map<String, Object> m = new LinkedHashMap<>();
         m.put("index", s.index);
         m.put("key", s.key);
         m.put("selector", s.selector);
         m.put("familyMembers", s.familyMembers);
         m.put("currentFamilyMember", s.currentMember);
         m.put("renderedItemId", s.renderedItemId);
         m.put("stackAccessorPresent", s.stackAccessorPresent);
         m.put("acceptsItemDrop", s.acceptsItemDrop);
         m.put("rawState", s.rawState);
         return m;
      }
   }

   private static final class GuiScaleTask extends VisualEditorAudit.Task {
      final int scale;
      int settle;

      GuiScaleTask(int scale) {
         super("gui-scale-" + scale, "Set GUI scale " + scale + ", resize display, assert real framebuffer screenshot and source integrity", 500);
         this.scale = scale;
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            this.note = "setting guiScale=" + this.scale + " and resizing";
            VisualEditorAudit.mc.options.guiScale().set(this.scale);
            VisualEditorAudit.resizeUi();
            this.phase = 1;
            this.settle = 0;
            return null;
         } else if (!VisualEditorAudit.ensureVisualTick()) {
            return null;
         } else if (++this.settle < 12) {
            return null;
         } else {
            VisualEditorAudit.State state = VisualEditorAudit.captureState();
            Map<String, Object> win = VisualEditorAudit.windowInfo();
            int sWidth = VisualEditorAudit.mc.screen.width;
            int sHeight = VisualEditorAudit.mc.screen.height;
            VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
            r.put("requestedGuiScale", this.scale);
            r.put("actualGuiScaleOption", VisualEditorAudit.mc.options.guiScale().get());
            r.put("screenWidth", sWidth);
            r.put("screenHeight", sHeight);
            r.put("window", win);
            r.put("visualSourceSha256", VisualEditorAudit.sha256(state.source));
            r.put("visualStatus", state.status);
            r.check(
               "guiScale option set to " + this.scale,
               (Integer)VisualEditorAudit.mc.options.guiScale().get() == this.scale,
               VisualEditorAudit.mc.options.guiScale().get()
            );
            r.check(
               "visual screen active after resize",
               VisualEditorAudit.isVisualScreen(VisualEditorAudit.mc.screen),
               VisualEditorAudit.mc.screen == null ? "null" : VisualEditorAudit.mc.screen.getClass().getName()
            );
            r.check(
               "visual source unchanged after resize",
               state.source
                  .equals(
                     SEED_CODE
                  ),
               "diff="
                  + VisualEditorAudit.diffMap(
                     SEED_CODE,
                     state.source
                  )
            );
            r.check("logical screen has positive dimensions", sWidth > 0 && sHeight > 0, sWidth + "x" + sHeight);
            if (this.scale == 1) {
               VisualEditorAudit.scale1Width = sWidth;
            }

            if (this.scale == 2 && VisualEditorAudit.scale1Width > 0) {
               r.check(
                  "scale 2 uses narrower logical width than scale 1",
                  sWidth < VisualEditorAudit.scale1Width,
                  "scale1=" + VisualEditorAudit.scale1Width + " scale2=" + sWidth
               );
            }

            if (!VisualEditorAudit.snap("visual-gui-scale-" + this.scale)) {
               return null;
            } else {
               try {
                  int[] wh = VisualEditorAudit.pngSize(VisualEditorAudit.shotDir.resolve("visual-gui-scale-" + this.scale + ".png"));
                  r.put("screenshotPixels", Map.of("width", wh[0], "height", wh[1]));
                  r.check("screenshot PNG has real rendered pixels", wh[0] > 0 && wh[1] > 0, wh[0] + "x" + wh[1]);
               } catch (Throwable var8) {
                  r.check("screenshot PNG readable", false, VisualEditorAudit.rootMessage(var8));
               }

               return r;
            }
         }
      }
   }

   private static final class HitTarget {
      Rect2i area;
      final Map<String, Object> info = new LinkedHashMap<>();
   }

   private static final class HoverPauseTask extends VisualEditorAudit.Task {
      VisualEditorAudit.Slot target;
      Rect2i preview;
      String memberStart = "";
      long timeStart;
      long timeRelease;
      long timeResumed;
      int tickStart;
      int tickRelease;
      boolean pausedDuringHover = true;
      final long holdMs = Math.max(2600L, Long.getLong("ae2lf.probe.visualHoverHoldMs", 3200L));
      final long timeoutMs = Long.getLong("ae2lf.probe.visualHoverResumeTimeoutMs", 20000L);
      int scrollProbes;

      HoverPauseTask() {
         super("family-hover-pauses-rotation", "Hover over family preview >2.5s: member must not change; moving mouse away must resume rotation", 1400);
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (age < 4) {
               return null;
            } else if (this.scrollProbes == 0) {
               try {
                  VisualEditorAudit.call(VisualEditorAudit.mc.screen, "selectNode", new Class[]{String.class}, null);
               } catch (Throwable var9) {
               }

               VisualEditorAudit.resetWorkspaceScrollToTop();
               this.scrollProbes++;
               return null;
            } else {
               VisualEditorAudit.State state = VisualEditorAudit.captureState();
               this.target = VisualEditorAudit.firstFamilySlot(state, 2);
               if (this.target == null) {
                  if (this.scrollProbes++ < 90) {
                     VisualEditorAudit.wheelWorkspace(1.0);
                     return null;
                  } else {
                     return VisualEditorAudit.Result.fail("no visible multi-member family slot for hover pause test; " + VisualEditorAudit.familySummary(state));
                  }
               } else {
                  this.preview = VisualEditorAudit.previewArea(VisualEditorAudit.mc.screen, this.target);
                  if (this.preview == null) {
                     return VisualEditorAudit.Result.fail("no preview area for hover pause test");
                  } else {
                     NativeIdInput.move(
                        VisualEditorAudit.mc, this.preview.getX() + this.preview.getWidth() / 2.0, this.preview.getY() + this.preview.getHeight() / 2.0
                     );
                     this.phase = 1;
                     return null;
                  }
               }
            }
         } else if (this.phase == 1) {
            this.note = "waiting hover state to settle";
            if (age < 8) {
               return null;
            } else {
               VisualEditorAudit.State state = VisualEditorAudit.captureState();
               this.memberStart = VisualEditorAudit.currentMemberOf(state.slots, this.target.index, this.target.key);
               if (this.memberStart.isEmpty()) {
                  return VisualEditorAudit.Result.fail("currentFamilyMember empty at hover start; " + VisualEditorAudit.familySummary(state));
               } else {
                  this.timeStart = System.nanoTime();
                  this.tickStart = VisualEditorAudit.globalTick;
                  this.phase = 2;
                  return null;
               }
            }
         } else if (this.phase == 2) {
            this.note = "holding hover over preview";
            VisualEditorAudit.State state = VisualEditorAudit.captureState();
            String current = VisualEditorAudit.currentMemberOf(state.slots, this.target.index, this.target.key);
            long elapsedMs = (System.nanoTime() - this.timeStart) / 1000000L;
            if (!current.equals(this.memberStart)) {
               this.pausedDuringHover = false;
               return this.failHover(current, elapsedMs);
            } else if (elapsedMs < this.holdMs || VisualEditorAudit.globalTick - this.tickStart < 55) {
               return null;
            } else if (!VisualEditorAudit.snap("family-hover-held")) {
               return null;
            } else {
               VisualEditorAudit.State held = VisualEditorAudit.captureState();
               String heldMember = VisualEditorAudit.currentMemberOf(held.slots, this.target.index, this.target.key);
               if (!heldMember.equals(this.memberStart)) {
                  this.pausedDuringHover = false;
                  return this.failHover(heldMember, elapsedMs);
               } else {
                  double[] away = this.awayPoint(this.preview);
                  NativeIdInput.move(VisualEditorAudit.mc, away[0], away[1]);
                  this.timeRelease = System.nanoTime();
                  this.tickRelease = VisualEditorAudit.globalTick;
                  this.phase = 3;
                  return null;
               }
            }
         } else {
            this.note = "observing rotation after mouse left preview";
            VisualEditorAudit.State state = VisualEditorAudit.captureState();
            String current = VisualEditorAudit.currentMemberOf(state.slots, this.target.index, this.target.key);
            long sinceReleaseMs = (System.nanoTime() - this.timeRelease) / 1000000L;
            if (current.equals(this.memberStart)) {
               if (sinceReleaseMs > this.timeoutMs) {
                  VisualEditorAudit.Result r = VisualEditorAudit.Result.fail("rotation did not resume after moving mouse away within " + this.timeoutMs + " ms");
                  r.put("memberAtHoverStart", this.memberStart);
                  r.put("memberAfterLeaving", current);
                  r.put("previewArea", VisualEditorAudit.rectMap(this.preview));
                  VisualEditorAudit.snap("family-hover-not-resumed");
                  return r;
               } else {
                  return null;
               }
            } else {
               this.timeResumed = System.nanoTime();
               if (!VisualEditorAudit.snap("family-hover-resumed")) {
                  return null;
               } else {
                  VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
                  r.put("targetSlot", this.target.toMap(true));
                  r.put("previewArea", VisualEditorAudit.rectMap(this.preview));
                  r.put("holdMsRequested", this.holdMs);
                  r.put("holdElapsedMs", (this.timeRelease - this.timeStart) / 1000000L);
                  r.put("memberAtHoverStart", this.memberStart);
                  r.put("memberAfterLeaving", current);
                  r.put("msToResumeAfterLeaving", sinceReleaseMs);
                  r.put("awayPoint", Map.of("x", this.awayPoint(this.preview)[0], "y", this.awayPoint(this.preview)[1]));
                  r.put("familyMembers", this.target.familyMembers);
                  r.check("known multi-member family has >=2 members", this.target.familyMembers.size() >= 2, this.target.familyMembers);
                  r.check(
                     "member stayed fixed while hovering >2.5s",
                     this.pausedDuringHover && this.timeRelease - this.timeStart >= 2500000000L,
                     "heldMs=" + (this.timeRelease - this.timeStart) / 1000000L + " member=" + this.memberStart
                  );
                  r.check(
                     "rotation resumed after moving mouse away",
                     !current.equals(this.memberStart) && !this.memberStart.isEmpty(),
                     "start=" + this.memberStart + " resumed=" + current
                  );
                  return r;
               }
            }
         }
      }

      private VisualEditorAudit.Result failHover(String current, long elapsedMs) throws Exception {
         VisualEditorAudit.Result r = VisualEditorAudit.Result.fail(
            "currentFamilyMember changed while hovering preview before hold elapsed: '" + this.memberStart + "' -> '" + current + "' at " + elapsedMs + " ms"
         );
         r.put("targetSlot", this.target.toMap(true));
         r.put("previewArea", VisualEditorAudit.rectMap(this.preview));
         r.put("memberAtHoverStart", this.memberStart);
         r.put("memberDuringHover", current);
         r.put("elapsedMsAtChange", elapsedMs);
         r.put("holdMsRequested", this.holdMs);
         r.put("frameAtFailure", current);
         VisualEditorAudit.snap("family-hover-not-paused");
         return r;
      }

      private double[] awayPoint(Rect2i avoid) {
         int w = VisualEditorAudit.mc.screen == null ? 320 : VisualEditorAudit.mc.screen.width;
         int h = VisualEditorAudit.mc.screen == null ? 240 : VisualEditorAudit.mc.screen.height;
         double[][] candidates = new double[][]{{3.0, 3.0}, {w - 3.0, 3.0}, {3.0, h - 3.0}, {w - 3.0, h - 3.0}};

         for (double[] p : candidates) {
            if (!avoid.contains((int)p[0], (int)p[1])) {
               return p;
            }
         }

         return new double[]{Math.max(1, avoid.getX() - 6), Math.max(1, avoid.getY() - 6)};
      }
   }

   private static final class LocaleTask extends VisualEditorAudit.Task {
      final String code;
      CompletableFuture<?> reload;
      String restoreCode = "";
      CompletableFuture<?> restoreReload;
      VisualEditorAudit.Result pendingResult;
      int settle;

      LocaleTask(String id, String code) {
         super(id, "Switch language to " + code + " via LanguageManager and verify visual screen/source", 900);
         this.code = code;
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            this.note = "setting selected language " + this.code + " and reloading resources";
            NativeIdInput.move(mc, 4, 4);
            VisualEditorAudit.mc.getLanguageManager().setSelected(this.code);
            VisualEditorAudit.mc.options.languageCode = this.code;
            this.reload = VisualEditorAudit.mc.reloadResourcePacks();
            this.phase = 1;
            return null;
         } else if (this.phase == 1) {
            this.note = "waiting language resource reload";
            if (this.reload.isDone() && VisualEditorAudit.mc.getOverlay() == null) {
               this.phase = 2;
               this.settle = 0;
               return null;
            } else {
               return null;
            }
         } else if (this.phase == 2) {
            this.note = "recovering/verifying visual screen after language reload";
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 10) {
               return null;
            } else {
               VisualEditorAudit.State state = VisualEditorAudit.captureState();
               VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
               r.put("requestedLocale", this.code);
               r.put("selectedLanguageOption", VisualEditorAudit.mc.options.languageCode);
               r.put("window", VisualEditorAudit.windowInfo());
               r.put("translatedCodePage", Component.translatable("gui.ae2lpt.factory.code_page").getString());
               r.put("translatedSave", Component.translatable("gui.ae2lpt.factory.save").getString());
               r.put("visualStatus", state.status);
               r.put("resourceSlotCount", state.slots.size());
               r.put("widgets", VisualEditorAudit.collectWidgets().stream().map(VisualEditorAudit.WidgetInfo::toMap).toList());
               r.check(
                  "language option selected " + this.code,
                  this.code.equals(VisualEditorAudit.mc.options.languageCode),
                  VisualEditorAudit.mc.options.languageCode
               );
               r.check(
                  "screen remains FactoryVisualScreen",
                  VisualEditorAudit.isVisualScreen(VisualEditorAudit.mc.screen),
                  VisualEditorAudit.mc.screen == null ? "null" : VisualEditorAudit.mc.screen.getClass().getName()
               );
               r.check(
                  "visual source unchanged after locale reload",
                  state.source
                     .equals(
                        SEED_CODE
                     ),
                  "diff="
                     + VisualEditorAudit.diffMap(
                        SEED_CODE,
                        state.source
                     )
               );
               r.check(
                  "translated labels resolve (no raw translation keys)",
                  !Component.translatable("gui.ae2lpt.factory.code_page").getString().startsWith("gui."),
                  Component.translatable("gui.ae2lpt.factory.code_page").getString()
               );
               if (!VisualEditorAudit.snap("visual-locale-" + this.code)) {
                  return null;
               } else {
                  this.restoreCode = VisualEditorAudit.originalLanguageCode.isEmpty() ? "en_us" : VisualEditorAudit.originalLanguageCode;
                  if (!this.restoreCode.equals(this.code)) {
                     VisualEditorAudit.mc.getLanguageManager().setSelected(this.restoreCode);
                     VisualEditorAudit.mc.options.languageCode = this.restoreCode;
                     this.restoreReload = VisualEditorAudit.mc.reloadResourcePacks();
                     this.pendingResult = r;
                     this.phase = 3;
                     return null;
                  } else {
                     return r;
                  }
               }
            }
         } else {
            this.note = "waiting for restored locale resource reload before continuing screenshots";
            return this.restoreReload == null || this.restoreReload.isDone() && VisualEditorAudit.mc.getOverlay() == null ? this.pendingResult : null;
         }
      }
   }

   private static final class OpenTerminalTask extends VisualEditorAudit.Task {
      CompletableFuture<Void> pending;
      CompletableFuture<Void> openPending;
      int settle;
      int syncTicks;

      OpenTerminalTask() {
         super("open-terminal-editor", "Place Loop Factory Network Terminal in flat world and open FactoryEditorScreen", 1600);
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            this.note = "scheduling server terminal placement, pattern/draft seed and teleport";
            this.pending = VisualEditorAudit.runOnServer(
               p -> {
                  ServerLevel level = p.level();
                  int gy = level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, 4, 4);

                  for (int x = 2; x <= 6; x++) {
                     for (int z = 2; z <= 6; z++) {
                        level.setBlockAndUpdate(new BlockPos(x, gy - 1, z), Blocks.STONE.defaultBlockState());
                     }
                  }

                  BlockPos pos = new BlockPos(4, gy, 4);
                  level.setBlockAndUpdate(pos, ((FactoryBlock)FactoryContent.TERMINAL.get()).defaultBlockState());
                  if (level.getBlockEntity(pos) instanceof FactoryBlockEntity host) {
                     ItemStack pattern = ((FactoryPatternItem)ModItems.LOOP_FACTORY_PATTERN.get()).getDefaultInstance();
                     pattern.set(
                        (DataComponentType)FactoryPatternData.TYPE.get(),
                        new FactoryPatternData(
                           SEED_CODE,
                           host.factoryId(),
                           ItemStack.EMPTY
                        )
                     );
                     host.factoryPatterns().setItemDirect(0, pattern);
                     host.setFactoryDraft(
                        SEED_CODE
                     );
                     VisualEditorAudit.terminalPos = pos;
                     p.closeContainer();
                     p.connection.teleport(4.5, gy, 6.5, 180.0F, 20.0F);
                  } else {
                     throw new IllegalStateException("FactoryBlockEntity missing at " + pos);
                  }
               }
            );
            this.phase = 1;
            this.syncTicks = 0;
            return null;
         } else if (this.phase == 1) {
            this.note = "waiting server placement future then client block entity sync before openMenu";
            if (!this.pending.isDone()) {
               return null;
            } else {
               this.pending.join();
               if (VisualEditorAudit.mc.player == null || VisualEditorAudit.mc.level == null || VisualEditorAudit.terminalPos == null) {
                  return null;
               } else if (!(VisualEditorAudit.mc.level.getBlockEntity(VisualEditorAudit.terminalPos) instanceof FactoryBlockEntity)) {
                  return null;
               } else if (++this.syncTicks < 25) {
                  return null;
               } else {
                  this.note = "client received terminal block entity; scheduling separate server openMenu";
                  this.openPending = VisualEditorAudit.runOnServer(p -> {
                     p.closeContainer();
                     if (p.level().getBlockEntity(VisualEditorAudit.terminalPos) instanceof FactoryBlockEntity host) {
                        host.openMenu(p, MenuLocators.forBlockEntity(host));
                     } else {
                        throw new IllegalStateException("Terminal missing before openMenu at " + VisualEditorAudit.terminalPos);
                     }
                  });
                  this.phase = 2;
                  return null;
               }
            }
         } else if (this.phase == 2) {
            this.note = "waiting separate openMenu future";
            if (!this.openPending.isDone()) {
               return null;
            } else {
               this.openPending.join();
               this.phase = 3;
               this.settle = 0;
               return null;
            }
         } else {
            this.note = "waiting FactoryEditorScreen";
            boolean match = VisualEditorAudit.mc.screen != null && VisualEditorAudit.mc.screen.getClass().getSimpleName().equals("FactoryEditorScreen");
            if (!match) {
               return null;
            } else if (++this.settle < 8) {
               return null;
            } else {
               String value;
               try {
                  value = VisualEditorAudit.editorValue();
               } catch (Throwable var5) {
                  if (age < 500) {
                     return null;
                  }

                  throw var5;
               }

               VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
               r.put("terminalPos", VisualEditorAudit.terminalPos == null ? null : VisualEditorAudit.terminalPos.toShortString());
               r.put("screen", VisualEditorAudit.mc.screen.getClass().getName());
               r.put("editorLengthUtf16", value.length());
               r.put("editorSha256", VisualEditorAudit.sha256(value));
               r.put(
                  "seedSha256",
                  VisualEditorAudit.sha256(
                     SEED_CODE
                  )
               );
               r.put("editorEndsWithNewline", value.endsWith("\n"));
               r.put("editorValue", value);
               r.check("FactoryEditorScreen opened from real menu", match, VisualEditorAudit.mc.screen.getClass().getName());
               r.check(
                  "editor received seeded nested program verbatim",
                  value.equals(
                     SEED_CODE
                  ),
                  "sha=" + VisualEditorAudit.sha256(value)
               );
               r.check(
                  "seed includes comment/blank/trailing comment/final newline",
                  value.startsWith("# VisualEditorAudit") && value.contains("# 行尾注释：铁锭") && value.contains("\n\n") && value.endsWith("\n"),
                  "length=" + value.length()
               );
               return !VisualEditorAudit.snap("editor-code-baseline") ? null : r;
            }
         }
      }
   }

   private static final class PaletteDragShowcaseTask extends VisualEditorAudit.Task {
      Rect2i origin;
      String baseline = "";
      String validSourceAfter = "";
      String invalidSourceAfter = "";
      boolean validSnap;
      boolean invalidSnap;
      boolean dragFlag;
      double lastX;
      double lastY;
      double startX;
      double startY;
      double targetX;
      double targetY;
      int settle;
      boolean directFallback;
      boolean directInvalidFallback;
      boolean invalidDragFlag;

      void directDrag(double sx, double sy, double tx, double ty) throws Exception {
         Object screen = VisualEditorAudit.mc.screen;
         Class<?> mbi = Class.forName("net.minecraft.client.input.MouseButtonInfo");
         Object info = mbi.getConstructor(int.class, int.class).newInstance(0, 0);
         Class<?> mbe = Class.forName("net.minecraft.client.input.MouseButtonEvent");
         Constructor<?> ctor = mbe.getConstructor(double.class, double.class, mbi);
         Object down = ctor.newInstance(sx, sy, info);
         screen.getClass().getMethod("mouseClicked", mbe, boolean.class).invoke(screen, down, false);
         double px = sx;
         double py = sy;
         int steps = 8;
         Method dragM = screen.getClass().getMethod("mouseDragged", mbe, double.class, double.class);

         for (int i = 1; i <= steps; i++) {
            double nx = sx + (tx - sx) * i / steps;
            double ny = sy + (ty - sy) * i / steps;
            Object ev = ctor.newInstance(nx, ny, info);
            dragM.invoke(screen, ev, nx - px, ny - py);
            px = nx;
            py = ny;
         }

         this.lastX = px;
         this.lastY = py;
      }

      void dragSteps(double sx, double sy, double tx, double ty) {
         double px = sx;
         double py = sy;
         int steps = 8;

         for (int i = 1; i <= steps; i++) {
            double nx = sx + (tx - sx) * i / steps;
            double ny = sy + (ty - sy) * i / steps;
            NativeIdInput.drag(VisualEditorAudit.mc, nx, ny, 0, nx - px, ny - py);
            px = nx;
            py = ny;
         }

         this.lastX = px;
         this.lastY = py;
      }

      PaletteDragShowcaseTask() {
         super(
            "palette-drag-snap-highlight",
            "Real palette drag: valid target shows seam/snap highlight before release and inserts via document; undo restores; illegal target has no snap and leaves source unchanged",
            1700
         );
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (age < 4) {
               return null;
            } else {
               this.baseline = VisualEditorAudit.readVisualSource();

               try {
                  VisualEditorAudit.call(VisualEditorAudit.mc.screen, "selectNode", new Class[]{String.class}, null);
               } catch (Throwable var6) {
               }

               VisualEditorAudit.resetWorkspaceScrollToTop();
               this.origin = VisualEditorAudit.paletteBlockRect("wait");
               if (this.origin == null) {
                  return VisualEditorAudit.Result.fail("native 'wait' palette block not found via paletteHits/paletteRows");
               } else {
                  this.settle = 0;
                  this.phase = 1;
                  return null;
               }
            }
         } else if (this.phase == 1) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 4) {
               return null;
            } else {
               this.startX = this.origin.getX() + this.origin.getWidth() / 2.0;
               this.startY = this.origin.getY() + this.origin.getHeight() / 2.0;
               NativeIdInput.move(VisualEditorAudit.mc, this.startX, this.startY);
               NativeIdInput.press(VisualEditorAudit.mc, this.startX, this.startY, 0);
               Rect2i panel = VisualEditorAudit.visualPanelRect(VisualEditorAudit.mc.screen);
               this.targetX = panel.getX() + panel.getWidth() * 0.62;
               this.targetY = panel.getY() + panel.getHeight() * 0.52;
               this.settle = 0;
               this.phase = 7;
               return null;
            }
         } else if (this.phase == 7) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 3) {
               return null;
            } else {
               this.dragSteps(this.startX, this.startY, this.targetX, this.targetY);
               this.settle = 0;
               this.phase = 2;
               return null;
            }
         } else if (this.phase == 2) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 4) {
               return null;
            } else {
               Map<String, Object> st = VisualEditorAudit.paletteDragState(VisualEditorAudit.mc.screen);
               this.dragFlag = Boolean.TRUE.equals(st.get("dragging"));
               Rect2i snap = (Rect2i)st.get("snap");
               this.validSnap = snap != null;
               if (!this.validSnap && !this.directFallback) {
                  NativeIdInput.release(VisualEditorAudit.mc, this.lastX, this.lastY, 0);
                  this.directFallback = true;

                  try {
                     if (!VisualEditorAudit.readVisualSource().equals(this.baseline)) {
                        VisualEditorAudit.call(VisualEditorAudit.mc.screen, "undoVisual", new Class[0]);

                        try {
                           VisualEditorAudit.call(VisualEditorAudit.mc.screen, "selectNode", new Class[]{String.class}, null);
                        } catch (Throwable var7) {
                        }

                        VisualEditorAudit.resetWorkspaceScrollToTop();
                     }

                     if (!VisualEditorAudit.readVisualSource().equals(this.baseline)) {
                        return VisualEditorAudit.Result.fail(
                           "could not restore baseline after native click fallback: "
                              + VisualEditorAudit.diffMap(this.baseline, VisualEditorAudit.readVisualSource())
                        );
                     } else {
                        this.directDrag(this.startX, this.startY, this.targetX, this.targetY);
                        this.settle = 0;
                        this.phase = 2;
                        return null;
                     }
                  } catch (Throwable var8) {
                     VisualEditorAudit.Result r = VisualEditorAudit.Result.fail(
                        "valid palette drag produced no snap highlight: "
                           + st
                           + " palette="
                           + VisualEditorAudit.rectMap(this.origin)
                           + " end="
                           + this.lastX
                           + ","
                           + this.lastY
                           + " direct="
                           + VisualEditorAudit.rootMessage(var8)
                     );
                     r.put("panel", VisualEditorAudit.rectMap(VisualEditorAudit.visualPanelRect(VisualEditorAudit.mc.screen)));
                     return r;
                  }
               } else if (!this.validSnap) {
                  NativeIdInput.release(VisualEditorAudit.mc, this.lastX, this.lastY, 0);
                  VisualEditorAudit.Result r = VisualEditorAudit.Result.fail(
                     "valid palette drag produced no snap highlight: "
                        + st
                        + " palette="
                        + VisualEditorAudit.rectMap(this.origin)
                        + " end="
                        + this.lastX
                        + ","
                        + this.lastY
                        + " directFallback=true"
                  );
                  r.put("panel", VisualEditorAudit.rectMap(VisualEditorAudit.visualPanelRect(VisualEditorAudit.mc.screen)));
                  return r;
               } else if (!VisualEditorAudit.readVisualSource().equals(this.baseline)) {
                  NativeIdInput.release(VisualEditorAudit.mc, this.lastX, this.lastY, 0);
                  return VisualEditorAudit.Result.fail("source changed during drag before release");
               } else if (!VisualEditorAudit.snap("palette-drag-valid-highlight")) {
                  NativeIdInput.release(VisualEditorAudit.mc, this.lastX, this.lastY, 0);
                  return null;
               } else {
                  NativeIdInput.release(VisualEditorAudit.mc, this.lastX, this.lastY, 0);
                  this.settle = 0;
                  this.phase = 3;
                  return null;
               }
            }
         } else if (this.phase == 3) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 8) {
               return null;
            } else {
               this.validSourceAfter = VisualEditorAudit.readVisualSource();
               if (this.validSourceAfter.equals(this.baseline)) {
                  return VisualEditorAudit.Result.fail("valid palette drop did not change source");
               } else {
                  boolean undone = Boolean.TRUE.equals(VisualEditorAudit.call(VisualEditorAudit.mc.screen, "undoVisual", new Class[0]));
                  if (!undone) {
                     return VisualEditorAudit.Result.fail("undoVisual returned false after valid palette drop");
                  } else {
                     this.settle = 0;
                     this.phase = 4;
                     return null;
                  }
               }
            }
         } else if (this.phase == 4) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 6) {
               return null;
            } else if (!VisualEditorAudit.readVisualSource().equals(this.baseline)) {
               return VisualEditorAudit.Result.fail("undo did not restore baseline after palette drop");
            } else {
               try {
                  VisualEditorAudit.call(VisualEditorAudit.mc.screen, "selectNode", new Class[]{String.class}, null);
               } catch (Throwable var10) {
               }

               VisualEditorAudit.resetWorkspaceScrollToTop();
               this.startX = this.origin.getX() + this.origin.getWidth() / 2.0;
               this.startY = this.origin.getY() + this.origin.getHeight() / 2.0;
               Rect2i panel = VisualEditorAudit.visualPanelRect(VisualEditorAudit.mc.screen);
               this.targetX = VisualEditorAudit.mc.screen.width / 2.0;
               this.targetY = Math.max(4.0, panel.getY() - 8.0);
               if (this.directFallback) {
                  try {
                     this.directDrag(this.startX, this.startY, this.targetX, this.targetY);
                     this.directInvalidFallback = true;
                     this.settle = 0;
                     this.phase = 5;
                     return null;
                  } catch (Throwable var9) {
                     return VisualEditorAudit.Result.fail("direct invalid drag dispatch failed: " + VisualEditorAudit.rootMessage(var9));
                  }
               } else {
                  NativeIdInput.move(VisualEditorAudit.mc, this.startX, this.startY);
                  NativeIdInput.press(VisualEditorAudit.mc, this.startX, this.startY, 0);
                  this.settle = 0;
                  this.phase = 8;
                  return null;
               }
            }
         } else if (this.phase == 8) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 3) {
               return null;
            } else {
               this.dragSteps(this.startX, this.startY, this.targetX, this.targetY);
               this.settle = 0;
               this.phase = 5;
               return null;
            }
         } else if (this.phase == 5) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 4) {
               return null;
            } else {
               Map<String, Object> st = VisualEditorAudit.paletteDragState(VisualEditorAudit.mc.screen);
               this.invalidDragFlag = VisualEditorAudit.boolOf(st.get("dragging"));
               this.invalidSnap = st.get("snap") != null;
               if (!this.invalidDragFlag && !this.directInvalidFallback) {
                  NativeIdInput.release(VisualEditorAudit.mc, this.lastX, this.lastY, 0);
                  this.directInvalidFallback = true;

                  try {
                     if (!VisualEditorAudit.readVisualSource().equals(this.baseline)) {
                        VisualEditorAudit.call(VisualEditorAudit.mc.screen, "undoVisual", new Class[0]);

                        try {
                           VisualEditorAudit.call(VisualEditorAudit.mc.screen, "selectNode", new Class[]{String.class}, null);
                        } catch (Throwable var11) {
                        }

                        VisualEditorAudit.resetWorkspaceScrollToTop();
                     }

                     this.directDrag(this.startX, this.startY, this.targetX, this.targetY);
                     this.settle = 0;
                     this.phase = 5;
                     return null;
                  } catch (Throwable var12) {
                  }
               }

               if (!VisualEditorAudit.snap("palette-drag-invalid-no-highlight")) {
                  return null;
               } else {
                  NativeIdInput.release(VisualEditorAudit.mc, this.lastX, this.lastY, 0);
                  this.settle = 0;
                  this.phase = 6;
                  return null;
               }
            }
         } else if (this.phase == 6) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 8) {
               return null;
            } else {
               this.invalidSourceAfter = VisualEditorAudit.readVisualSource();
               VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
               r.put("paletteRect", VisualEditorAudit.rectMap(this.origin));
               r.put("validDragFlag", this.dragFlag);
               r.put("validSnap", this.validSnap);
               r.put("invalidSnap", this.invalidSnap);
               r.put("validSourceChanged", !this.validSourceAfter.equals(this.baseline));
               r.put("invalidSourceUnchanged", this.invalidSourceAfter.equals(this.baseline));
               r.put("directFallback", this.directFallback);
               r.put("directInvalidFallback", this.directInvalidFallback);
               r.put("invalidDragFlag", this.invalidDragFlag);
               r.put("sourceAfterValidSha256", VisualEditorAudit.sha256(this.validSourceAfter));
               r.put("baselineSha256", VisualEditorAudit.sha256(this.baseline));
               r.check(
                  "real palette drag reaches a legal seam with highlight before release",
                  this.dragFlag && this.validSnap && !this.validSourceAfter.equals(this.baseline),
                  "dragFlag=" + this.dragFlag + " validSnap=" + this.validSnap + " sourceChanged=" + !this.validSourceAfter.equals(this.baseline)
               );
               r.check(
                  "valid release inserts via the document and undo restores baseline",
                  !this.validSourceAfter.equals(this.baseline) && this.invalidSourceAfter.equals(this.baseline),
                  "validChanged=" + !this.validSourceAfter.equals(this.baseline) + " restored=" + this.invalidSourceAfter.equals(this.baseline)
               );
               r.check(
                  "dragging to non-target area shows no snap and release leaves source unchanged",
                  !this.invalidSnap && this.invalidSourceAfter.equals(this.baseline),
                  "invalidSnap=" + this.invalidSnap
               );
               return r;
            }
         } else {
            return null;
         }
      }
   }

   // Run through screen callbacks. The only direct writes seed independent test documents.
   private static final String QUICK_SAMPLE =
      "import Input,Output\nwhile true do\n    get 64 #c:ingots from Input\n    put 64 #c:ingots into Output\n    wait 20 tick";
   private static final String QUICK_ID = "minecraft:diamond";
   private static final String QUICK_REPEAT = QUICK_SAMPLE.replace("#c:ingots", "minecraft:iron_ingot");
   private static final String QUICK_CHANGED = QUICK_REPEAT.replace("minecraft:iron_ingot into", QUICK_ID + " into");

   private static boolean compiles(String source) {
      try { FactoryCompiler.compile(source, false); return true; }
      catch (RuntimeException badSource) { return false; }
   }

   private static boolean isQuickPage() {
      return mc.screen != null && mc.screen.getClass().getSimpleName().equals("FactoryEditorScreen")
         && Boolean.TRUE.equals(optionalCall(mc.screen, "blocksMode"));
   }

   private static void rightClickGear(WidgetInfo gear) {
      if (gear == null) throw new IllegalStateException("The AE2 configuration gear is missing");
      if (!isQuickPage()) {
         clickWidget(gear);
         if (!isQuickPage()) throw new IllegalStateException("Left click failed to enter the block page");
      }
      NativeIdInput.click(mc, gear.cx(), gear.cy(), 1);
   }

   private static void quickKey(int key, int modifiers) {
      mc.screen.keyPressed(new KeyEvent(key, 0, modifiers));
   }

   private static void quickType(String text) {
      for (int cp : text.codePoints().toArray()) {
         mc.screen.charTyped(new net.minecraft.client.input.CharacterEvent(cp));
      }
   }

   private static void fixture(String s) throws Exception {
      call(mc.screen, "setEditorSource", new Class[]{String.class}, s);
   }

   private static String readQuick() throws Exception {
      return (String)call(readMember(mc.screen, "blocks"), "source", new Class[0]);
   }

   private static int offsetX() throws Exception {
      return ((Rect2i)call(mc.screen, "getCodeDropArea", new Class[0])).getX() - 8;
   }

   private static int offsetY() throws Exception {
      return ((Rect2i)call(mc.screen, "getCodeDropArea", new Class[0])).getY() - 30;
   }

   private static void hitQuick(int x, int y) throws Exception {
      NativeIdInput.click(mc, offsetX() + x, offsetY() + y, 0);
   }

   private static void toggleQuick() {
      WidgetInfo gear = findWidget("open");
      if (gear == null) throw new IllegalStateException("Configuration gear missing");
      clickWidget(gear);
      NativeIdInput.move(mc, 4, 4);
   }

   private abstract static class QuickTask extends Task {
      final Result report = Result.ok();
      int delay;
      QuickTask(String id, String description) {super(id,description,2200);}
      void next(int ticks) {this.phase++; this.delay=ticks;}
      void exact(String label, String expected, String actual) {
         report.check(label, expected.equals(actual), diffMap(expected, actual));
         report.put(label,actual);
      }
      void idlePointer() {NativeIdInput.move(mc,4,4);}
   }

   private static void doubleQuick(int x, int y) throws Exception {
      hitQuick(x,y);
      hitQuick(x,y);
   }

   private static final class QuickGestureTask extends QuickTask {
      private long start;
      private final String[] lines = QUICK_SAMPLE.split("\n");
      private final String reordered = String.join("\n",lines[0],lines[1],lines[4],lines[3],lines[2]);
      private final String inserted = String.join("\n",lines[0],lines[1],lines[4],lines[2],lines[3]);
      private final String commented = QUICK_SAMPLE.replace("while true do","while true do\n    # keep");

      QuickGestureTask() {
         super("quick-block-gestures", "Test selection, inline edit, held exchange, insertion, Escape, short swipes and annotated source");
      }

      private Object property(String name) { return readMember(readMember(mc.screen, "blocks"), name); }
      private void checkSelection(int index) {
         report.check("selection " + phase, Integer.valueOf(index).equals(property("selected")), property("selected"));
         report.check("no text edit " + phase, Boolean.FALSE.equals(property("textEdit")), property("textEdit"));
         report.check("no numeric edit " + phase, Integer.valueOf(-1).equals(property("editRow")), property("editRow"));
      }
      private boolean elapsed() { return System.nanoTime() - start >= 430_000_000L; }

      @Override Result tick(int age) throws Exception {
         if (delay-- > 0) return null;
         note = "quick gestures " + phase;
         int x = offsetX(), y = offsetY();
         switch (phase) {
            case 0 -> {
               if (!isQuickPage()) return Result.fail("quick page missing");
               fixture(QUICK_SAMPLE);
               idlePointer();
               next(6);
            }
            case 1 -> {
               hitQuick(258,74);
               checkSelection(2);
               start = System.nanoTime();
               next(3);
            }
            case 2 -> {
               if (!elapsed() || !snap("gesture-quick-selected")) return null;
               hitQuick(258,74);
               checkSelection(-1);
               exact("single clicks do not edit",QUICK_SAMPLE,readQuick());
               next(4);
            }
            case 3 -> {
               if (!snap("gesture-quick-overview")) return null;
               doubleQuick(258,90);
               report.check("double click targets item ID", "res".equals(property("textKey"))
                       && Integer.valueOf(3).equals(property("textRow")), property("textKey"));
               quickType("minecraft:diamond");
               idlePointer();
               next(4);
            }
            case 4 -> {
               if (!snap("gesture-quick-edit-id")) return null;
               quickKey(257,0);
               exact("type replaces only the second selector", QUICK_SAMPLE.replace("#c:ingots into","minecraft:diamond into"),readQuick());
               sendUndoKey();
               exact("undo inline change", QUICK_SAMPLE,readQuick());
               doubleQuick(104,106);
               report.check("double click on wait body opens amount",Integer.valueOf(4).equals(property("editRow")), property("editRow"));
               quickKey(256,0);
               doubleQuick(99,58);
               report.check("double click loop opens condition", "condition".equals(property("textKey")),property("textKey"));
               quickType("false");
               quickKey(257,0);
               exact("loop changes only condition",QUICK_SAMPLE.replace("while true","while false"),readQuick());
               sendUndoKey();
               exact("undo loop restores template",QUICK_SAMPLE,readQuick());
               report.check("template still active",Boolean.FALSE.equals(property("generic")),property("generic"));
               next(5);
            }
            case 5 -> {
               NativeIdInput.press(mc,x+108,y+74,0);
               NativeIdInput.drag(mc,x+108,y+106,0,0,32);
               NativeIdInput.release(mc,x+108,y+106,0);
               exact("short swipe never changes source",QUICK_SAMPLE,readQuick());
               checkSelection(-1);
               hitQuick(108,74);
               hitQuick(280,111);
               checkSelection(-1);
               next(4);
            }
            case 6, 10, 13, 16, 19, 22 -> {
               int py = phase == 10 ? 106 : 74;
               NativeIdInput.press(mc,x+108,y+py,0);
               start = System.nanoTime();
               next(2);
            }
            case 7, 11, 14, 17, 20, 23 -> {
               if (!elapsed()) return null;
               if (phase == 7 && !snap("gesture-quick-held")) return null;
               int py = phase == 11 ? 106 : 74;
               int ty = phase == 11 ? 68 : phase == 14 ? 139 : phase == 23 ? 74 : 106;
               if (phase != 23) NativeIdInput.drag(mc,x+108,y+ty,0,0,ty-py);
               next(6);
            }
            case 8, 12, 15, 18, 21, 24 -> {
               if (phase == 8 && !snap("gesture-quick-swap-preview")) return null;
               if (phase == 12 && !snap("gesture-quick-insert-preview")) return null;
               if (phase == 21 && !snap("gesture-complex-swap-preview")) return null;
               exact("preview keeps source " + phase, phase == 21 ? commented : QUICK_SAMPLE, readQuick());
               if (phase == 18) quickKey(256,0);
               int ty = phase == 12 ? 68 : phase == 15 ? 139 : phase == 24 ? 74 : 106;
               NativeIdInput.release(mc,x+108,y+ty,0);
               idlePointer();
               if (phase == 12) {
                  exact("release at seam inserts",inserted,readQuick());
                  sendUndoKey();
                  exact("one undo restores insertion",QUICK_SAMPLE,readQuick());
               }
               if (phase == 15 || phase == 18 || phase == 24) exact("cancel or hold in place " + phase,QUICK_SAMPLE,readQuick());
               if (phase == 18) fixture(commented);
               if (phase == 21) {
                  exact("annotated exchange retains comments",reordered.replace("while true do","while true do\n    # keep"),readQuick());
                  sendUndoKey();
                  exact("one undo restores annotated exchange",commented,readQuick());
                  fixture(QUICK_SAMPLE);
               }
               next(6);
            }
            case 9 -> {
               if (!snap("gesture-quick-swapped")) return null;
               exact("non-adjacent face swap",reordered,readQuick());
               checkSelection(4);
               sendUndoKey();
               exact("one undo restores both rows",QUICK_SAMPLE,readQuick());
               next(4);
            }
            default -> {
               report.check("Escape did not close editor",isQuickPage(),mc.screen.getClass().getName());
               fixture(SEED_CODE);
               idlePointer();
               return report;
            }
         }
         return null;
      }
   }

   private static final class CondenserTitleTask extends QuickTask {
      private CompletableFuture<?> pending;
      private int index;
      private final String[] names = {"loop-zh","native-zh","custom-zh","loop-en","native-en"};
      private final String[] titles = {"循环物质聚合器","物质聚合器","测试机 07","Loop Matter Condenser","Matter Condenser"};
      private BlockPos position(int slot) { return terminalPos.offset(slot == 0 ? 1 : slot == 1 ? -1 : 2,0,0); }

      CondenserTitleTask() {
         super("loop-condenser-titles","Open both AE2 menus on the integrated server and check default, original and named titles");
      }

      private void language(String code) {
         mc.getLanguageManager().setSelected(code);
         mc.options.languageCode = code;
         pending = mc.reloadResourcePacks();
      }

      @Override Result tick(int age) throws Exception {
         if (delay-- > 0) return null;
         note = "condenser " + index + " stage " + phase;
         if (pending != null) {
            if (!pending.isDone() || mc.getOverlay() != null) return null;
            pending.join();
            pending = null;
         }
         switch (phase) {
            case 0 -> {
               idlePointer();
               pending = runOnServer(p -> {
                  p.closeContainer();
                  ServerLevel level = p.level();
                  for (int slot = 0; slot < 3; slot++) {
                     var pos = position(slot);
                     var block = slot == 1 ? appeng.core.definitions.AEBlocks.CONDENSER.block()
                             : com.example.ae2lightoptimizer.block.ModBlocks.LOOP_CONDENSER.get();
                     level.setBlockAndUpdate(pos, block.defaultBlockState());
                     if (!(level.getBlockEntity(pos) instanceof appeng.blockentity.misc.CondenserBlockEntity host))
                        throw new IllegalStateException("Condenser missing at " + pos);
                     if (slot == 2) host.setName(titles[2]);
                  }
               });
               next(12);
            }
            case 1 -> {
               for (int slot = 0; slot < 3; slot++) {
                  if (!(mc.level.getBlockEntity(position(slot)) instanceof appeng.blockentity.misc.CondenserBlockEntity)) return null;
               }
               if (index == 0 || index == 3) language(index == 0 ? "zh_cn" : "en_us");
               next(7);
            }
            case 2 -> {
               BlockPos pos = position(index % 3);
               pending = runOnServer(p -> {
                  var host = p.level().getBlockEntity(pos);
                  if (!appeng.menu.MenuOpener.open(appeng.menu.implementations.CondenserMenu.TYPE,p,MenuLocators.forBlockEntity(host)))
                     throw new IllegalStateException("AE2 refused condenser at " + pos);
               });
               next(12);
            }
            case 3 -> {
               if (mc.screen == null || !mc.screen.getClass().getSimpleName().equals("CondenserScreen")) return null;
               if (!snap("condenser-" + names[index])) return null;
               // Use the same override/fallback pair as AEBaseScreen.drawText. The menu title alone
               // does not prove what the style draws on screen.
               Map<?,?> overrides = (Map<?,?>)readMember(mc.screen,"textOverrides");
               Object replacement = overrides.get("dialog_title");
               var style = (appeng.client.gui.style.ScreenStyle)call(mc.screen,"getStyle",new Class[0]);
               Component fallback = style.getText().get("dialog_title").getText();
               Component actual = replacement == null ? null : (Component)readMember(replacement,"getContent");
               boolean hidden = replacement != null && Boolean.TRUE.equals(readMember(replacement,"isHidden"));
               report.check(names[index]+" visible", !hidden && (index%3 == 1 ? actual == null : actual != null),
                       "override=" + actual + ", hidden=" + hidden);
               String text = (actual == null ? fallback : actual).getString();
               exact(names[index],titles[index],text);
               report.put(names[index]+"-menu-title",mc.screen.getTitle().getString());
               pending = runOnServer(p -> { p.closeContainer(); });
               next(5);
            }
            case 4 -> {
               if (mc.screen instanceof appeng.client.gui.implementations.CondenserScreen) return null;
               index++;
               if (index < names.length) { phase = 1; return null; }
               pending = runOnServer(p -> {
                  ServerLevel level = p.level();
                  for (int slot = 0; slot < 3; slot++) level.removeBlock(position(slot),false);
               });
               next(5);
            }
            default -> { return report; }
         }
         return null;
      }
   }

   private static final class WorkspaceGestureTask extends QuickTask {
      private final String[] lines = QUICK_SAMPLE.split("\n");
      private long start;
      private final String reordered = String.join("\n",lines[0],lines[1],lines[4],lines[3],lines[2]);
      private final String inserted = String.join("\n",lines[0],lines[1],lines[4],lines[2],lines[3]);
      private double[] from, to;

      WorkspaceGestureTask() {
         super("workspace-block-gestures","Use real pointer events on the full editor to toggle, reorder, undo and edit");
      }

      private int number(Object owner, String key) { return ((Number)readMember(owner,key)).intValue(); }

      private double[] face(String id, boolean seam) {
         Object screen = requireVisual();
         double ox = ((Number)canvasNumber(screen,"originX")).doubleValue();
         double oy = ((Number)canvasNumber(screen,"originY")).doubleValue();
         double scale = ((Number)canvasNumber(screen,"scale")).doubleValue();
         if (readMember(screen,"cards") instanceof List<?> cards) {
            for (Object card : cards) {
               if (!id.equals(readMember(card,"nodeId"))) continue;
               return new double[]{ox + scale*(number(card,"x")+9),oy + scale*(number(card,"y")+
                       (seam ? 1.5 : "n2".equals(id) ? 8 : number(card,"h")/2.0))};
            }
         } else {
            for (Object row : (List<?>)readMember(screen,"workspaceRows")) {
               if (!id.equals(readMember(readMember(row,"node"),"id")) || number(row,"kind") != 0) continue;
               int x = number(screen,"workX") + 3 + number(row,"depth")*11;
               int y = number(screen,"workY") + 14 + number(row,"y") - number(screen,"workspaceScroll");
               return new double[]{ox + scale*(x+9), oy + scale*(y+(seam ? 1.5 : 8))};
            }
         }
         throw new IllegalStateException("No workspace face for " + id);
      }

      private void click(String id) {
         double[] xy = face(id,false);
         NativeIdInput.click(mc,xy[0],xy[1],0);
      }

      private void selected(String id) {
         Object actual = readMember(mc.screen,"selectedId");
         report.check("selection " + phase,java.util.Objects.equals(id,actual),String.valueOf(actual));
      }

      @Override Result tick(int age) throws Exception {
         if (delay-- > 0) return null;
         note = "workspace gestures " + phase;
         switch (phase) {
            case 0 -> {
               if (!isQuickPage()) return Result.fail("quick page missing");
               fixture(QUICK_SAMPLE);
               rightClickGear(findWidget("open"));
               idlePointer();
               next(10);
            }
            case 1 -> {
               exact("opened fixture",QUICK_SAMPLE,readVisualSource());
               click("n3");
               selected("n3");
               report.check("single click leaves text unfocused",readMember(mc.screen,"edit") == null
                       && (!(readMember(mc.screen,"inspectorBoxes") instanceof List<?> boxes) || boxes.isEmpty()),readVisualStatus());
               start = System.nanoTime();
               idlePointer();
               next(5);
            }
            case 2 -> {
               if (System.nanoTime()-start < 410_000_000L || !snap("gesture-workspace-selected")) return null;
               click("n3");
               selected(null);
               idlePointer();
               next(5);
            }
            case 3 -> {
               if (!snap("gesture-workspace-overview")) return null;
               exact("toggle leaves program unchanged",QUICK_SAMPLE,readVisualSource());
               next(3);
            }
            case 4, 8, 11 -> {
               from = face(phase == 8 ? "n5" : "n3",false);
               to = face(phase == 8 ? "n3" : "n5",phase == 8);
               NativeIdInput.press(mc,from[0],from[1],0);
               start = System.nanoTime();
               next(4);
            }
            case 5, 9, 12 -> {
               if (System.nanoTime()-start < 430_000_000L) return null;
               NativeIdInput.drag(mc,to[0],to[1],0,to[0]-from[0],to[1]-from[1]);
               next(6);
            }
            case 6, 10, 13 -> {
               if (phase == 6 && !snap("gesture-workspace-swap-preview")) return null;
               if (phase == 10 && !snap("gesture-workspace-insert-preview")) return null;
               exact("preview untouched " + phase,QUICK_SAMPLE,readVisualSource());
               if (phase == 13) quickKey(256,0);
               NativeIdInput.release(mc,to[0],to[1],0);
               idlePointer();
               if (phase == 10) {
                  exact("seam inserts",inserted,readVisualSource());
                  sendUndoKey();
                  exact("single undo restores insertion",QUICK_SAMPLE,readVisualSource());
               } else if (phase == 13) {
                  exact("Escape consumes held drag",QUICK_SAMPLE,readVisualSource());
               }
               next(6);
            }
            case 7 -> {
               if (!snap("gesture-workspace-swapped")) return null;
               selected("n3");
               exact("exchange",reordered,readVisualSource());
               sendUndoKey();
               exact("single undo restores exchange",QUICK_SAMPLE,readVisualSource());
               next(6);
            }
            case 14 -> {
               click("n3"); click("n3");
               selected("n3");
               idlePointer();
               next(6);
            }
            case 15 -> {
               if (!snap("gesture-workspace-edit")) return null;
               Object edit = readMember(mc.screen,"edit");
               boolean editor = edit != null ? "selector".equals(readMember(edit,"path"))
                       : mc.screen.getFocused() instanceof net.minecraft.client.gui.components.EditBox;
               report.check("double click focuses a field",editor,readVisualStatus());
               quickType("minecraft:diamond");
               idlePointer();
               next(5);
            }
            case 16 -> {
               if (readMember(mc.screen,"edit") != null) quickKey(257,0);
               exact("double click replaces selector",QUICK_SAMPLE.replace("#c:ingots from","minecraft:diamond from"),readVisualSource());
               call(mc.screen,"switchToCode",new Class[0]);
               next(7);
            }
            case 17 -> {
               if (!isQuickPage()) return Result.fail("return from full editor failed");
               exact("full editor wrote back to quick page",QUICK_SAMPLE.replace("#c:ingots from","minecraft:diamond from"),readQuick());
               fixture(QUICK_SAMPLE);
               rightClickGear(findWidget("open"));
               next(8);
            }
            case 18 -> {
               click("n2"); click("n2");
               idlePointer();
               next(7);
            }
            case 19 -> {
               if (!snap("gesture-workspace-logic")) return null;
               boolean logic = Boolean.TRUE.equals(readMember(mc.screen,"exprOpen")) || readMember(mc.screen,"condEditor") != null;
               report.check("double click loop edits logic",logic,readVisualStatus());
               if (logic) quickKey(256,0);
               exact("logic cancelled without mutation",QUICK_SAMPLE,readVisualSource());
               call(mc.screen,"switchToCode",new Class[0]);
               next(7);
            }
            default -> {
               fixture(SEED_CODE);
               idlePointer();
               return report;
            }
         }
         return null;
      }
   }

   private static final class OperandGestureTask extends QuickTask {
      private static final String ORIGINAL = QUICK_SAMPLE.replace("while true do", "while 2 < 9 do");
      private long start;
      private double[] from, to;

      OperandGestureTask() {
         super("condition-block-gestures","Use pointer gestures on numeric operands and commit exactly one condition change");
      }

      private int number(Object owner, String key) { return ((Number)readMember(owner,key)).intValue(); }

      private double[] operand(String path) {
         Object screen = requireVisual();
         double ox = ((Number)canvasNumber(screen,"originX")).doubleValue();
         double oy = ((Number)canvasNumber(screen,"originY")).doubleValue();
         double scale = ((Number)canvasNumber(screen,"scale")).doubleValue();
         if (readMember(screen,"exprTreeHits") instanceof List<?> hits) {
            for (Object hit : hits) {
               if ("expr_text".equals(readMember(hit,"kind")) && path.equals(readMember(hit,"path"))) {
                  return new double[]{ox + scale*(number(hit,"x")+number(hit,"w")/2.0),
                          oy + scale*(number(hit,"y")+number(hit,"h")/2.0)};
               }
            }
         } else {
            for (Object hit : (List<?>)readMember(screen,"exprHits")) {
               if ("row".equals(readMember(hit,"kind")) && path.equals(readMember(hit,"arg"))) {
                  Object r = readMember(hit,"area");
                  return new double[]{ox + scale*(number(r,"getX")+number(r,"getWidth")/2.0),
                          oy + scale*(number(r,"getY")+number(r,"getHeight")/2.0)};
               }
            }
         }
         throw new IllegalStateException("No operand " + path + " on " + readVisualStatus());
      }

      private void click(String path) {
         double[] xy = operand(path);
         NativeIdInput.click(mc,xy[0],xy[1],0);
      }

      private String emitted() {
         return stringOf(optionalCall(mc.screen,"expressionEmittedText"));
      }

      @Override Result tick(int age) throws Exception {
         if (delay-- > 0) return null;
         note = "condition gestures " + phase;
         switch (phase) {
            case 0 -> {
               if (!isQuickPage()) return Result.fail("quick page missing");
               fixture(ORIGINAL);
               rightClickGear(findWidget("open"));
               idlePointer();
               next(8);
            }
            case 1 -> {
               exact("opened numeric fixture",ORIGINAL,readVisualSource());
               Object opened = call(mc.screen,"openExpressionEditor",new Class[]{String.class,String.class},"n2","condition");
               report.check("opened comparison",Boolean.TRUE.equals(opened),readVisualStatus());
               next(7);
            }
            case 2 -> {
               exact("initial draft","2 < 9",emitted());
               click("root.left");
               report.check("selected the left number only",Boolean.FALSE.equals(readMember(mc.screen,"exprOverview"))
                       && readMember(mc.screen,"exprEdit")==null && !(mc.screen.getFocused() instanceof net.minecraft.client.gui.components.EditBox),emitted());
               idlePointer();
               start = System.nanoTime();
               next(6);
            }
            case 3 -> {
               if (System.nanoTime()-start < 410_000_000L || !snap("gesture-operand-selected")) return null;
               click("root.left");
               report.check("returned to overview",Boolean.TRUE.equals(readMember(mc.screen,"exprOverview")),emitted());
               idlePointer();
               next(5);
            }
            case 4 -> {
               if (!snap("gesture-operand-overview")) return null;
               from = operand("root.left");
               to = operand("root.right");
               NativeIdInput.press(mc,from[0],from[1],0);
               start = System.nanoTime();
               next(4);
            }
            case 5 -> {
               if (System.nanoTime()-start < 430_000_000L) return null;
               NativeIdInput.drag(mc,to[0],to[1],0,to[0]-from[0],to[1]-from[1]);
               next(6);
            }
            case 6 -> {
               if (!snap("gesture-operand-swap-preview")) return null;
               exact("preview preserves draft","2 < 9",emitted());
               NativeIdInput.release(mc,to[0],to[1],0);
               idlePointer();
               next(6);
            }
            case 7 -> {
               if (!snap("gesture-operand-swapped")) return null;
               exact("swapped both operands","9 < 2",emitted());
               exact("draft isolated",ORIGINAL,readVisualSource());
               sendUndoKey();
               exact("draft undo","2 < 9",emitted());
               quickKey(89,2);
               exact("draft redo","9 < 2",emitted());
               sendUndoKey();
               exact("undo again","2 < 9",emitted());
               next(7);
            }
            case 8 -> {
               click("root.right"); click("root.right");
               idlePointer();
               next(5);
            }
            case 9 -> {
               if (!snap("gesture-operand-edit")) return null;
               report.check("double click entered number editor",readMember(mc.screen,"exprEdit")!=null
                       || mc.screen.getFocused() instanceof net.minecraft.client.gui.components.EditBox,emitted());
               quickType("7");
               if (readMember(mc.screen,"exprEdit")!=null) quickKey(257,0);
               next(5);
            }
            case 10 -> {
               exact("replace only right number","2 < 7",emitted());
               exact("edit remains in draft",ORIGINAL,readVisualSource());
               Object committed = call(mc.screen,"expressionConfirm",new Class[0]);
               report.check("commit valid draft",Boolean.TRUE.equals(committed),readVisualStatus());
               exact("write only changed condition",ORIGINAL.replace("2 < 9","2 < 7"),readVisualSource());
               sendUndoKey();
               exact("one document undo",ORIGINAL,readVisualSource());
               call(mc.screen,"switchToCode",new Class[0]);
               next(7);
            }
            default -> {
               fixture(SEED_CODE);
               idlePointer();
               return report;
            }
         }
         return null;
      }
   }

   private static final class QuickPaletteDragTask extends QuickTask {
      QuickPaletteDragTask() {
         super("quick-palette-drag", "Release wait on a seam, outside the board and after Escape");
      }

      @Override Result tick(int age) throws Exception {
         if (delay-- > 0) return null;
         this.note = "quick palette drag " + phase;
         int x = offsetX(), y = offsetY();
         switch (phase) {
            case 0 -> {
               if (!isQuickPage()) return Result.fail("quick page missing");
               fixture(QUICK_SAMPLE);
               next(7);
            }
            case 1, 5, 9 -> {
               NativeIdInput.press(mc,x+24,y+110,0);
               next(4);
            }
            case 2, 6, 10 -> {
               exact("press does not modify source " + phase, QUICK_SAMPLE,readQuick());
               int ty = phase == 6 ? 136 : 83;
               NativeIdInput.drag(mc,x+168,y+ty,0,144,ty-110);
               next(7);
            }
            case 3, 7, 11 -> {
               if (phase == 3 && !snap("control-drag-here")) return null;
               if (phase == 7 && !snap("control-drag-outside")) return null;
               exact("hover keeps source unchanged " + phase, QUICK_SAMPLE,readQuick());
               if (phase == 11) quickKey(256,0);
               NativeIdInput.release(mc,x+168,y+(phase == 7 ? 136 : 83),0);
               idlePointer();
               next(8);
            }
            case 4 -> {
               if (!snap("control-drag-inserted")) return null;
               exact("drop inserts wait between get and put", QUICK_SAMPLE.replace("    put 64","    wait 20 tick\n    put 64"),readQuick());
               hitQuick(338,42);
               exact("undo removes only dropped block",QUICK_SAMPLE,readQuick());
               next(7);
            }
            case 8 -> {
               exact("drop outside board cancels",QUICK_SAMPLE,readQuick());
               next(5);
            }
            case 12 -> {
               exact("Escape cancels before release",QUICK_SAMPLE,readQuick());
               report.check("editor still open",isQuickPage(),"Escape consumed by drag");
               idlePointer();
               next(5);
            }
            default -> { return report; }
         }
         return null;
      }
   }

   private static final class ControlLayoutTask extends QuickTask {
      private final String complex = QUICK_REPEAT.replace("while true do","while true do\n    # keep");
      ControlLayoutTask() {
         super("quick-controls", "Click the visible pickers, type a label, switch fields and inspect the source and undo stack");
      }

      @Override Result tick(int age) throws Exception {
         if (delay-- > 0) return null;
         this.note = "quick controls " + phase;
         switch (phase) {
            case 0 -> {
               if (!isQuickPage()) return Result.fail("quick page not active");
               fixture(QUICK_SAMPLE);
               idlePointer();
               next(5);
            }
            case 1 -> {
               hitQuick(195,75);
               next(5);
            }
            case 2 -> {
               if (!snap("control-label-menu")) return null;
               hitQuick(175,101);
               idlePointer();
               next(5);
            }
            case 3 -> {
               exact("device menu changes only source endpoint", QUICK_SAMPLE.replace("from Input","from Output"),readQuick());
               hitQuick(338,42);
               exact("undo button restores endpoint",QUICK_SAMPLE,readQuick());
               hitQuick(314,89);
               next(5);
            }
            case 4 -> {
               if (!snap("control-item-menu")) return null;
               hitQuick(270,61);
               idlePointer();
               next(6);
            }
            case 5 -> {
               exact("resource picker targets only second selector",QUICK_SAMPLE.replace("#c:ingots into","minecraft::item into"),readQuick());
               sendUndoKey();
               exact("resource menu undo restores both",QUICK_SAMPLE,readQuick());
               hitQuick(210,42);
               quickType("Buffer");
               quickKey(257,0);
               idlePointer();
               next(6);
            }
            case 6 -> {
               if (!snap("control-added-tag")) return null;
               exact("append imported label",QUICK_SAMPLE.replace("Input,Output","Input,Output,Buffer"),readQuick());
               sendUndoKey();
               exact("restore imports",QUICK_SAMPLE,readQuick());
               doubleQuick(229,74);
               quickKey(49,0); quickKey(50,0); quickKey(51,0); quickKey(52,0);
               idlePointer();
               next(5);
            }
            case 7 -> {
               if (!snap("control-number-edit")) return null;
               quickKey(257,0);
               exact("amount entered at visible position",QUICK_SAMPLE.replace("get 64","get 1234"),readQuick());
               fixture(complex);
               idlePointer();
               next(8);
            }
            case 8 -> {
               doubleQuick(180,89);
               quickKey(258,0);
               quickType("Inpt");
               quickKey(263,0);
               quickType("u");
               idlePointer();
               next(6);
            }
            case 9 -> {
               if (!snap("control-tab-to-tag")) return null;
               quickKey(257,0);
               exact("Tab and caret insert at destination only",complex.replace("into Output","into Input"),readQuick());
               idlePointer();
               next(6);
            }
            case 10 -> {
               hitQuick(338,42);
               exact("complex undo button preserves comment",complex,readQuick());
               fixture(QUICK_SAMPLE.replace("get 64 #c:ingots", "get 64 minecraft::item!(minecraft:stone,minecraft:dirt)")
                     .replace("put 64 #c:ingots", "put 64 minecraft::fluid/minecraft:water"));
               next(5);
            }
            case 11 -> {
               var targets = (java.util.List<?>)call(mc.screen,"prototypeSlots",new Class[0]);
               report.check("fluid and compound selector have no JEI target", targets.isEmpty(), targets.toString());
               fixture(QUICK_SAMPLE);
               idlePointer();
               next(6);
            }
            case 12 -> {
               doubleQuick(229,74);
               quickKey(48,0);
               hitQuick(232,15);
               idlePointer();
               next(6);
            }
            case 13 -> {
               report.check("invalid draft keeps blocks visible", isQuickPage(), "zero quantity must not switch page");
               exact("invalid leaves source alone",QUICK_SAMPLE,readQuick());
               if (!snap("control-invalid-quantity")) return null;
               quickKey(259,0);
               quickKey(324,0);
               quickKey(322,0);
               hitQuick(232,15);
               idlePointer();
               next(6);
            }
            case 14 -> {
               if (!snap("control-code-mode")) return null;
               report.check("code tab opens code",!isQuickPage(),"code button at 232,15");
               String value=(String)call(mc.screen,"currentEditorSource",new Class[0]);
               exact("tab commits pending keypad digits",QUICK_SAMPLE.replace("get 64","get 42"),value);
               hitQuick(191,15);
               idlePointer();
               next(6);
            }
            case 15 -> {
               if (!snap("control-block-mode")) return null;
               report.check("blocks tab restores quick page",isQuickPage(),"blocks button at 191,15");
               exact("round trip keeps changed quantity",QUICK_SAMPLE.replace("get 64","get 42"),readQuick());
               fixture(QUICK_SAMPLE);
               idlePointer();
               next(5);
            }
            case 16 -> {
               doubleQuick(229,74);
               for (int digit=0;digit<11;digit++) quickKey(49,0);
               quickKey(257,0);
               exact("overflow does not commit the first ten digits",QUICK_SAMPLE,readQuick());
               idlePointer();
               next(7);
            }
            case 17 -> {
               if (!snap("control-overflow")) return null;
               quickKey(259,0);
               quickKey(257,0);
               exact("correcting the overflow accepts ten digits",QUICK_SAMPLE.replace("get 64","get 1111111111"),readQuick());
               sendUndoKey();
               exact("undo after correcting overflow",QUICK_SAMPLE,readQuick());
               fixture(QUICK_SAMPLE);
               idlePointer();
               next(6);
            }
            case 18 -> {
               fixture("while true do\n    wait 3 tick\nwhile true do\n    wait 6 tick");
               idlePointer();
               next(6);
            }
            case 19 -> {
               if (!snap("control-sibling-loops")) return null;
               Object blocks = readMember(mc.screen,"blocks");
               report.check("two loops use independent AST frames",Boolean.TRUE.equals(optionalCall(blocks,"isGeneric")),"two siblings");
               exact("two separate loop bodies","while true do\n    wait 3 tick\nwhile true do\n    wait 6 tick",readQuick());
               fixture(QUICK_SAMPLE);
               idlePointer();
               next(6);
            }
            default -> { return report; }
         }
         return null;
      }
   }

   private static final class QuickReferenceTask extends QuickTask {
      private final String complex = "import Input,Output\n# keep me\nwhile true do\n    get 64 minecraft:iron_ingot from Input # same\n    put 64 minecraft:iron_ingot into Output # second\n    wait 20 tick\n";
      QuickReferenceTask() {
         super("quick-fields-real-input", "Code and reference slots via the AE2 gear, native button, character and key callbacks; source, cancel, undo, resize and tail scrolling");
      }
      @Override Result tick(int age) throws Exception {
         if (this.delay-- > 0) return null;
         this.note = "quick field step " + this.phase;
         switch (this.phase) {
            case 0 -> {
               if (!isQuickPage()) return Result.fail("quick page not active");
               fixture(QUICK_SAMPLE.substring(0,QUICK_SAMPLE.length()-1));
               toggleQuick();
               next(8);
            }
            case 1 -> {
               report.check("gear exposes native source editor", !isQuickPage(), mc.screen.getClass().getName());
               hitQuick(285,75);
               quickKey(269,0);
               quickType("k");
               next(5);
            }
            case 2 -> {
               if (!snap("quick-native-code-typed")) return null;
               exact("typed native code", QUICK_SAMPLE, editorValue());
               toggleQuick();
               next(8);
            }
            case 3 -> {
               exact("latest code visible on left click", QUICK_SAMPLE, readQuick());
               if (!snap("quick-template-after-typing")) return null;
               doubleQuick(141,105);
               quickKey(51,0);
               quickKey(55,0);
               quickKey(257,0);
               next(6);
            }
            case 4 -> {
               exact("number edit confirmed",QUICK_SAMPLE.replace("20 tick","37 tick"),readQuick());
               resizeUi();
               next(7);
            }
            case 5 -> {
               exact("resize keeps pending blocks",QUICK_SAMPLE.replace("20 tick","37 tick"),readQuick());
               sendUndoKey();
               exact("number undo keeps both imports",QUICK_SAMPLE,readQuick());
               hitQuick(24,110);
               mc.screen.mouseScrolled(offsetX()+210,offsetY()+96,0,-15);
               idlePointer();
               next(9);
            }
            case 6 -> {
               if (!snap("quick-sixth-row-scrolled")) return null;
               exact("new row is in the program",QUICK_SAMPLE+"\n    wait 20 tick",readQuick());
               sendUndoKey();
               exact("palette undo keeps both imports",QUICK_SAMPLE,readQuick());
               fixture("import Input,Output\nwhile true do");
               next(10);
            }
            case 7 -> {
               if (!snap("quick-loop-empty-draft")) return null;
               exact("empty loop draft preserved","import Input,Output\nwhile true do",readQuick());
               fixture(QUICK_REPEAT);
               next(9);
            }
            case 8 -> {
               if (!snap("quick-id-duplicates-before")) return null;
               doubleQuick(258,89);
               quickKey(65,2);
               quickType(QUICK_ID);
               next(6);
            }
            case 9 -> {
               if (!snap("quick-id-editing")) return null;
               quickKey(257,0);
               idlePointer();
               next(9);
            }
            case 10 -> {
               if (!snap("quick-id-duplicates-after")) return null;
               exact("only second item changed",QUICK_CHANGED,readQuick());
               report.check("edited item compiles",compiles(readQuick()),readQuick());
               doubleQuick(257,73);
               quickKey(65,2);
               quickType("minecraft:gold_ingot");
               quickKey(256,0);
               next(7);
            }
            case 11 -> {
               exact("escape discards resource edit",QUICK_CHANGED,readQuick());
               sendUndoKey();
               exact("ID edit undo restores every character",QUICK_REPEAT,readQuick());
               doubleQuick(258,89);
               quickKey(65,2);
               quickType("#minecraft:planks");
               quickKey(257,0);
               next(8);
            }
            case 12 -> {
               if (!snap("quick-family-edit")) return null;
               exact("typed resource family",QUICK_REPEAT.replace("minecraft:iron_ingot into","#minecraft:planks into"),readQuick());
               toggleQuick();
               next(7);
            }
            case 13 -> {
               exact("family written back to native editor", QUICK_REPEAT.replace("minecraft:iron_ingot into","#minecraft:planks into"), editorValue());
               toggleQuick();
               fixture(complex);
               next(10);
            }
            case 14 -> {
               if (!snap("quick-complex-before")) return null;
               doubleQuick(180,89);
               quickKey(65,2);
               quickType(QUICK_ID);
               next(8);
            }
            case 15 -> {
               if (!snap("quick-complex-editing")) return null;
               quickKey(257,0);
               idlePointer();
               next(9);
            }
            case 16 -> {
               if (!snap("quick-complex-after")) return null;
               exact("complex edit leaves comments and first reference intact",
                  complex.replace("minecraft:iron_ingot into", QUICK_ID+" into"),readQuick());
               sendUndoKey();
               exact("complex undo restores original source",complex,readQuick());
               fixture(QUICK_SAMPLE);
               idlePointer();
               next(5);
            }
            default -> {return report;}
         }
         return null;
      }
   }

   private static final class QuickIngredientTask extends QuickTask {
      private static final String FAMILY = QUICK_SAMPLE.replace("#c:ingots", "#minecraft:planks");
      private static final String JEI_ID = "minecraft:iron_ingot";
      private long t0, tick0;
      private double sx, sy, tx, ty;
      QuickIngredientTask() {
         super("quick-jei-and-family", "Native family previews and a real JEI list drag to only the second visible light-block slot");
      }
      private long clock() {
         Object value = readMember(readMember(mc.screen,"blocks"), "rotationClock");
         return value instanceof Number n ? n.longValue() : -1;
      }
      private void startClock() { t0=System.nanoTime(); tick0=clock(); }
      private boolean elapsed(long ms) {return System.nanoTime()-t0 >= ms*1000000L;}
      private void restore() throws Exception {
         ViewerIdInput.search("jei", "");
         fixture(SEED_CODE);
         mc.options.guiScale().set(originalGuiScale);
         resizeUi();
         idlePointer();
      }
      @Override Result tick(int age) throws Exception {
         if (this.delay-- > 0) return null;
         this.note="quick JEI step " + this.phase;
         switch (this.phase) {
            case 0 -> {
               if (!isQuickPage()) return Result.fail("factory block page is missing");
               idlePointer();
               fixture(FAMILY);
               next(14);
            }
            case 1 -> {
               if (!snap("quick-planks-a")) return null;
               startClock();
               next(4);
            }
            case 2 -> {
               if (!elapsed(2780)) return null;
               if (!snap("quick-planks-b")) return null;
               report.check("rotation advances in the light page",tick0>=0 && clock()>tick0 && clock()/2500!=tick0/2500,tick0+" -> "+clock());
               NativeIdInput.move(mc,offsetX()+271,offsetY()+74);
               next(8);
            }
            case 3 -> {
               if (!snap("quick-planks-hover-a")) return null;
               startClock();
               next(5);
            }
            case 4 -> {
               if (!elapsed(2850)) return null;
               if (!snap("quick-planks-hover-b")) return null;
               report.check("hover freezes preview independent of wall time",tick0>=0 && tick0==clock(),tick0+" -> "+clock());
               exact("rotation never edits source",FAMILY,readQuick());
               idlePointer();
               fixture(QUICK_SAMPLE.replace("#c:ingots from", "#ae2lpt:missing_visual_tag from").replace("#c:ingots into","minecraft::fluid/minecraft:water into"));
               next(11);
            }
            case 5 -> {
               if (!snap("quick-unknown-and-fluid")) return null;
               fixture(QUICK_SAMPLE);
               mc.options.guiScale().set(1);
               resizeUi();
               next(22);
            }
            case 6 -> {
               if (!IdInsertionJeiObserver.ready() && age<600) return null;
               ViewerIdInput.search("jei", jeiQuery(JEI_ID));
               next(32);
            }
            case 7 -> {
               Rect2i panel=new Rect2i(offsetX(),offsetY(),360,236);
               double[] src=ViewerIdInput.findItem(mc,"jei",panel,JEI_ID);
               if (src==null && age<460) return null;
               if (!snap("quick-jei-before")) return null;
               report.check("JEI list is visible and contains iron",src!=null && IdInsertionJeiObserver.isListDisplayed(),windowInfo());
               if(src==null) {restore();phase=13;return null;}
               sx=src[0];sy=src[1];tx=offsetX()+274;ty=offsetY()+89;
               report.put("dragPoints",List.of(sx,sy,tx,ty));
               NativeIdInput.press(mc,sx,sy,0);
               next(5);
            }
            case 8 -> {
               NativeIdInput.drag(mc,(sx+tx)/2,(sy+ty)/2,0,(tx-sx)/2,(ty-sy)/2);
               next(5);
            }
            case 9 -> {
               NativeIdInput.drag(mc,tx,ty,0,(tx-sx)/2,(ty-sy)/2);
               next(6);
            }
            case 10 -> {
               if (!snap("quick-jei-drag")) return null;
               exact("source unmodified before JEI release",QUICK_SAMPLE,readQuick());
               NativeIdInput.release(mc,tx,ty,0);
               next(12);
            }
            case 11 -> {
               if (!snap("quick-jei-result")) return null;
               exact("JEI drop only changes the target slot",QUICK_SAMPLE.replace("#c:ingots into",JEI_ID+" into"),readQuick());
               report.check("source after JEI drop compiles",compiles(readQuick()),readQuick());
               sendUndoKey();
               idlePointer();
               next(7);
            }
            case 12 -> {
               if (!snap("quick-jei-undo")) return null;
               exact("JEI drop is undoable",QUICK_SAMPLE,readQuick());
               restore();
               next(12);
            }
            default -> {
               exact("native baseline restored",SEED_CODE,editorValue());
               return report;
            }
         }
         return null;
      }
   }


   private static final class PrototypeUiShotTask extends VisualEditorAudit.Task {
      int settle;
      CompletableFuture<?> langReload;
      VisualEditorAudit.WidgetInfo gear;
      String sample = "import Input,Output\nwhile true do\n    get 64 #c:ingots from Input\n    put 64 #c:ingots into Output\n    wait 20 tick";
      boolean complexGeneric;
      boolean complexParsed;
      int complexRows;
      String complexRoundtrip = "";
      boolean twoParsed;
      boolean threeParsed;
      boolean emptyParsed;
      int twoRows;
      int threeRows;
      int emptyRows;
        String tailTwo = "import Input,Buffer,Output\nwhile Output has minecraft:iron_ingot > 0 do\n    if Buffer has minecraft:iron_ingot < 128 do\n        wait 1 tick\n    else\n        wait 2 tick\nwait 3 tick";
        String tailThree = "import Input,Buffer,Output\nwhile Output has minecraft:iron_ingot > 0 do\n    while Input has minecraft:iron_ingot > 0 do\n        if Buffer has minecraft:iron_ingot < 128 do\n            wait 1 tick\nwait 2 tick";
        String emptyBody = "channel\ndone\nwait 1 tick";

      boolean checkedEnglish;

      PrototypeUiShotTask() {
         super(
            "prototype-ui-light-blocks-in-game",
            "Open real FactoryEditorScreen zh_cn; settings toggle sample light blocks<->code; then complex valid SEED_CODE full-AST block view and exact byte-for-byte roundtrip back to code",
            900
         );
      }

      Object ui() {
         try {
            return VisualEditorAudit.readMember(VisualEditorAudit.mc.screen, "blocks");
         } catch (Throwable var2) {
            return null;
         }
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            if (VisualEditorAudit.mc.screen == null || !VisualEditorAudit.mc.screen.getClass().getSimpleName().equals("FactoryEditorScreen")) {
               return null;
            } else if (++this.settle < 10) {
               return null;
            } else {
               if (!this.checkedEnglish) {
                  if (!"en_us".equals(mc.options.languageCode)) {
                     mc.getLanguageManager().setSelected("en_us");
                     mc.options.languageCode = "en_us";
                     this.langReload = mc.reloadResourcePacks();
                     this.settle = 0;
                     return null;
                  }
                  if (this.langReload != null && (!this.langReload.isDone() || mc.getOverlay() != null)) return null;
                  if (this.settle == 10 || !this.sample.equals(readQuick())) {
                     fixture(this.sample);
                     NativeIdInput.move(mc, 4, 4);
                     this.settle = 11;
                     return null;
                  }
                  if (this.settle < 20 || !VisualEditorAudit.snap("prototype-blocks-in-game-en")) return null;
                  if (!String.valueOf(readMember(ui(), "message")).equals(Component.translatable("gui.ae2lpt.factory.quick.help").getString())) {
                     return VisualEditorAudit.Result.fail("quick help did not use the active language");
                  }
                  this.checkedEnglish = true;
               }
               if (!"zh_cn".equals(VisualEditorAudit.mc.options.languageCode)) {
                  VisualEditorAudit.mc.getLanguageManager().setSelected("zh_cn");
                  VisualEditorAudit.mc.options.languageCode = "zh_cn";
                  this.langReload = VisualEditorAudit.mc.reloadResourcePacks();
               }

               this.phase = 1;
               this.settle = 0;
               return null;
            }
         } else if (this.phase == 1) {
            if (this.langReload == null || this.langReload.isDone() && VisualEditorAudit.mc.getOverlay() == null) {
               if (++this.settle < 12) {
                  return null;
               } else if (VisualEditorAudit.mc.screen != null && VisualEditorAudit.mc.screen.getClass().getSimpleName().equals("FactoryEditorScreen")) {
                  this.gear = VisualEditorAudit.findWidget("open");
                  if (this.gear == null) {
                     return VisualEditorAudit.Result.fail("settings visual button not found; widgets=" + VisualEditorAudit.widgetCandidatesJson());
                  } else {
                     VisualEditorAudit.call(VisualEditorAudit.mc.screen, "setEditorSource", new Class[]{String.class}, this.sample);
                     NativeIdInput.move(mc, 4, 4);
                     this.phase = 10;
                     this.settle = 0;
                     return null;
                  }
               } else {
                  return VisualEditorAudit.Result.fail("editor screen lost after language reload");
               }
            } else {
               return null;
            }
         } else if (this.phase == 10) {
            if (++this.settle < 18) {
               return null;
            } else if (!Boolean.TRUE.equals(VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "blocksMode"))) {
               return VisualEditorAudit.Result.fail("blocks mode not active initially");
            } else if (!String.valueOf(readMember(ui(), "message")).equals(Component.translatable("gui.ae2lpt.factory.quick.help").getString())
                    || !Component.translatable("gui.ae2lpt.factory.quick.get").getString().equals("声明来源")) {
               return VisualEditorAudit.Result.fail("quick labels retained old translations after language reload");
            } else if (!VisualEditorAudit.snap("prototype-blocks-in-game-zh")) {
               return null;
            } else {
               this.phase = 2;
               this.settle = 0;
               return null;
            }
         } else if (this.phase == 2) {
            if (++this.settle < 4) {
               return null;
            } else if (!String.valueOf(VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "blocksMode")).equals("true")) {
               return VisualEditorAudit.Result.fail("blocks mode unexpectedly off");
            } else {
               VisualEditorAudit.clickWidget(this.gear);
               NativeIdInput.move(mc, 4, 4);
               this.phase = 3;
               this.settle = 0;
               return null;
            }
         } else if (this.phase == 3) {
            if (++this.settle < 6) {
               return null;
            } else if (Boolean.TRUE.equals(VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "blocksMode"))) {
               return VisualEditorAudit.Result.fail("gear did not switch to code");
            } else if (!VisualEditorAudit.snap("prototype-code-in-game-zh")) {
               return null;
            } else {
               VisualEditorAudit.clickWidget(this.gear);
               NativeIdInput.move(mc, 4, 4);
               this.phase = 4;
               this.settle = 0;
               return null;
            }
         } else if (this.phase == 4) {
            if (++this.settle < 6) {
               return null;
            } else if (!Boolean.TRUE.equals(VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "blocksMode"))) {
               return VisualEditorAudit.Result.fail("gear did not switch back to blocks");
            } else if (!VisualEditorAudit.snap("prototype-blocks-return-in-game-zh")) {
               return null;
            } else {
               VisualEditorAudit.call(
                  VisualEditorAudit.mc.screen,
                  "setEditorSource",
                  new Class[]{String.class},
                  SEED_CODE
               );
               this.phase = 5;
               this.settle = 0;
               return null;
            }
         } else if (this.phase == 5) {
            if (++this.settle < 16) {
               return null;
            } else {
               Object ui = this.ui();
               this.complexGeneric = Boolean.TRUE.equals(VisualEditorAudit.optionalCall(ui, "isGeneric"));
               this.complexParsed = Boolean.TRUE.equals(VisualEditorAudit.optionalCall(ui, "genericParsed"));
               this.complexRows = VisualEditorAudit.optionalCall(ui, "genericRowCount") instanceof Number n ? n.intValue() : 0;
               if (!this.complexGeneric || !this.complexParsed || this.complexRows <= 5) {
                  return VisualEditorAudit.Result.fail(
                     "complex valid seed did not become a full AST visual block view: generic="
                        + this.complexGeneric
                        + " parsed="
                        + this.complexParsed
                        + " rows="
                        + this.complexRows
                        + " srcLen="
                        + SEED_CODE
                           .length()
                  );
               } else if (!VisualEditorAudit.snap("prototype-blocks-complex-zh")) {
                  return null;
               } else {
                  try {
                     VisualEditorAudit.call(ui, "scroll", new Class[]{double.class}, -3.0);
                  } catch (Throwable var5) {
                  }

                  this.phase = 51;
                  this.settle = 0;
                  return null;
               }
            }
         } else if (this.phase == 51) {
            if (++this.settle < 6) {
               return null;
            } else if (!VisualEditorAudit.snap("prototype-blocks-complex-nested-zh")) {
               return null;
            } else {
               this.phase = 6;
               this.settle = 0;
               return null;
            }
         } else if (this.phase == 6) {
            if (++this.settle < 4) {
               return null;
            } else {
               VisualEditorAudit.clickWidget(this.gear);
               NativeIdInput.move(mc, 4, 4);
               this.phase = 7;
               this.settle = 0;
               return null;
            }
         } else if (this.phase == 7) {
            if (++this.settle < 16) {
               return null;
            } else if (Boolean.TRUE.equals(VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "blocksMode"))) {
               return VisualEditorAudit.Result.fail("complex block view did not toggle to code");
            } else {
               Object sourceRead = VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "editorSource");
               if (sourceRead == null) {
                  sourceRead = VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "currentEditorSource");
               }

               if (sourceRead == null) {
                  sourceRead = VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "editorValue");
               }

               this.complexRoundtrip = String.valueOf(sourceRead);
               if (!this.complexRoundtrip
                  .equals(
                     SEED_CODE
                  )) {
                  return VisualEditorAudit.Result.fail(
                     "complex code -> visual blocks -> code lost bytes: "
                        + VisualEditorAudit.diffMap(
                           SEED_CODE,
                           this.complexRoundtrip
                        )
                  );
               } else if (!VisualEditorAudit.snap("prototype-code-complex-zh")) {
                  return null;
               } else {
                  VisualEditorAudit.clickWidget(this.gear);
               NativeIdInput.move(mc, 4, 4);
                  this.phase = 8;
                  this.settle = 0;
                  return null;
               }
            }
         } else if (this.phase == 8) {
            if (++this.settle < 6) {
               return null;
            } else if (!Boolean.TRUE.equals(VisualEditorAudit.optionalCall(VisualEditorAudit.mc.screen, "blocksMode"))) {
               return VisualEditorAudit.Result.fail("did not return to complex blocks view");
            } else if (!VisualEditorAudit.snap("prototype-blocks-complex-return-zh")) {
               return null;
            } else {
               VisualEditorAudit.call(VisualEditorAudit.mc.screen, "setEditorSource", new Class[]{String.class}, this.tailTwo);
               Object u2 = this.ui();
               this.twoParsed = Boolean.TRUE.equals(VisualEditorAudit.optionalCall(u2, "genericParsed"));
               this.twoRows = VisualEditorAudit.optionalCall(u2, "genericRowCount") instanceof Number n ? n.intValue() : 0;

               try {
                  VisualEditorAudit.call(u2, "scroll", new Class[]{double.class}, -100.0);
               } catch (Throwable var6) {
               }

               this.phase = 9;
               this.settle = 0;
               return null;
            }
         } else if (this.phase == 9) {
            if (++this.settle < 16) {
               return null;
            } else if (!VisualEditorAudit.snap("prototype-tail-double-feet-zh")) {
               return null;
            } else {
               VisualEditorAudit.call(VisualEditorAudit.mc.screen, "setEditorSource", new Class[]{String.class}, this.tailThree);
               Object u3 = this.ui();
               this.threeParsed = Boolean.TRUE.equals(VisualEditorAudit.optionalCall(u3, "genericParsed"));
               this.threeRows = VisualEditorAudit.optionalCall(u3, "genericRowCount") instanceof Number n ? n.intValue() : 0;

               try {
                  VisualEditorAudit.call(u3, "scroll", new Class[]{double.class}, -100.0);
               } catch (Throwable var7) {
               }

               this.phase = 12;
               this.settle = 0;
               return null;
            }
         } else if (this.phase == 12) {
            if (++this.settle < 16) {
               return null;
            } else if (!VisualEditorAudit.snap("prototype-tail-three-feet-zh")) {
               return null;
            } else {
               VisualEditorAudit.call(VisualEditorAudit.mc.screen, "setEditorSource", new Class[]{String.class}, this.emptyBody);
               Object u4 = this.ui();
               this.emptyParsed = Boolean.TRUE.equals(VisualEditorAudit.optionalCall(u4, "genericParsed"));
               this.emptyRows = VisualEditorAudit.optionalCall(u4, "genericRowCount") instanceof Number n ? n.intValue() : 0;
               this.phase = 13;
               this.settle = 0;
               return null;
            }
         } else if (this.phase != 13) {
            return null;
         } else if (++this.settle < 16) {
            return null;
         } else if (!VisualEditorAudit.snap("prototype-empty-body-zh")) {
            return null;
         } else {
            VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
            r.put("window", VisualEditorAudit.windowInfo());
            r.put("gearWidget", this.gear.toMap());
            r.put("sampleSourceExpected", this.sample);
            r.put(
               "seedSha256",
               VisualEditorAudit.sha256(
                  SEED_CODE
               )
            );
            r.put("complexRoundtripSha256", VisualEditorAudit.sha256(this.complexRoundtrip));
            r.put(
               "complexRoundtripExact",
               this.complexRoundtrip
                  .equals(
                     SEED_CODE
                  )
            );
            r.put("complexGeneric", this.complexGeneric);
            r.put("complexParsed", this.complexParsed);
            r.put("complexRows", this.complexRows);
            r.put("complexSample", this.complexRoundtrip.substring(0, Math.min(this.complexRoundtrip.length(), 380)));
            r.put("tailTwoParsed", this.twoParsed);
            r.put("tailTwoRows", this.twoRows);
            r.put("tailTwo", this.tailTwo);
            r.put("tailThreeParsed", this.threeParsed);
            r.put("tailThreeRows", this.threeRows);
            r.put("tailThree", this.tailThree);
            r.put("emptyParsed", this.emptyParsed);
            r.put("emptyRows", this.emptyRows);
            r.put("emptyBody", this.emptyBody);
            r.check(
               "settings button toggles sample light blocks page and native code editor in-place",
               VisualEditorAudit.mc.screen != null && VisualEditorAudit.mc.screen.getClass().getSimpleName().equals("FactoryEditorScreen"),
               VisualEditorAudit.mc.screen == null ? "null" : VisualEditorAudit.mc.screen.getClass().getSimpleName()
            );
            r.check(
               "complex legal native code parses into full-AST visual block rows (not fixed five-row sample)",
               this.complexGeneric && this.complexParsed && this.complexRows > 10,
               "generic=" + this.complexGeneric + " parsed=" + this.complexParsed + " rows=" + this.complexRows
            );
            r.check(
               "complex code -> visual blocks -> code is byte-for-byte identical",
               this.complexRoundtrip
                  .equals(
                     SEED_CODE
                  ),
               "lenBefore="
                  + SEED_CODE
                     .length()
                  + " lenAfter="
                  + this.complexRoundtrip.length()
                  + " diff="
                  + VisualEditorAudit.diffMap(
                     SEED_CODE,
                     this.complexRoundtrip
                  )
            );
            r.check(
               "double consecutive feet fixture compiles and has outside continuation row",
               this.twoParsed && this.twoRows >= 8 && compiles(this.tailTwo),
               "parsed=" + this.twoParsed + " rows=" + this.twoRows
            );
            r.check(
               "triple consecutive feet fixture parses with outside continuation row",
               this.threeParsed && this.threeRows >= 7 && compiles(this.tailThree),
               "parsed=" + this.threeParsed + " rows=" + this.threeRows
            );
            r.check("unfilled container draft is visible and remains uncompiled", this.emptyParsed && this.emptyRows >= 2 && !compiles(this.emptyBody), "parsed=" + this.emptyParsed + " rows=" + this.emptyRows);
            return r;
         }
      }
   }

   private static final class RefreshIndexTask extends VisualEditorAudit.Task {
      int settle;
      VisualEditorAudit.WidgetInfo button;
      VisualEditorAudit.State before;
      VisualEditorAudit.State after;
      Map<String, Integer> famBefore;
      Map<String, Integer> famAfter;
      Map<String, Object> signalsBefore;
      Map<String, Object> signalsAfter;
      int cacheBefore = -1;
      int cacheAfterClick = -1;
      List<Integer> identityBefore = List.of();
      List<Integer> identityAfterClick = List.of();
      boolean viaMethod;

      RefreshIndexTask() {
         super("index-refresh", "Click native index refresh button; assert source unchanged and observable index/member rebuild", 600);
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (age < 4) {
               return null;
            } else {
               this.before = VisualEditorAudit.captureState();
               VisualEditorAudit.refreshApiSnapshot();
               this.famBefore = VisualEditorAudit.familyIdentities(this.before.slots);
               this.signalsBefore = VisualEditorAudit.indexSignals(VisualEditorAudit.requireVisual());
               this.cacheBefore = VisualEditorAudit.indexCacheEntries();
               this.identityBefore = VisualEditorAudit.indexCacheIdentities();
               this.button = VisualEditorAudit.findWidget("refresh");
               if (this.button != null) {
                  VisualEditorAudit.clickWidget(this.button);
               } else {
                  this.viaMethod = true;

                  try {
                     VisualEditorAudit.call(VisualEditorAudit.requireVisual(), "refreshVisualIndex", new Class[0]);
                  } catch (Throwable var7) {
                     return VisualEditorAudit.Result.fail("refresh button not found and refreshVisualIndex() failed: " + VisualEditorAudit.rootMessage(var7));
                  }
               }

               this.cacheAfterClick = VisualEditorAudit.indexCacheEntries();
               this.identityAfterClick = VisualEditorAudit.indexCacheIdentities();
               this.phase = 1;
               this.settle = 0;
               return null;
            }
         } else if (!VisualEditorAudit.ensureVisualTick()) {
            return null;
         } else if (++this.settle < 8) {
            return null;
         } else {
            this.after = VisualEditorAudit.captureState();
            this.famAfter = VisualEditorAudit.familyIdentities(this.after.slots);
            this.signalsAfter = VisualEditorAudit.indexSignals(VisualEditorAudit.requireVisual());
            VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
            r.put("visualStatusBefore", this.before.status);
            r.put("visualStatusAfter", this.after.status);
            r.put("refreshButton", this.button == null ? null : this.button.toMap());
            r.put("trigger", this.button != null ? "native mouse click on refresh widget" : "directory method fallback: refreshVisualIndex()");
            r.put("sourceBeforeSha256", VisualEditorAudit.sha256(this.before.source));
            r.put("sourceAfterSha256", VisualEditorAudit.sha256(this.after.source));
            r.put("slotCountBefore", this.before.slots.size());
            r.put("slotCountAfter", this.after.slots.size());
            r.put("indexSignalsBefore", this.signalsBefore);
            r.put("indexSignalsAfter", this.signalsAfter);
            r.put("familyIdentityChanged", !this.famBefore.equals(this.famAfter));
            r.put("indexCacheEntriesBefore", this.cacheBefore);
            r.put("indexCacheEntriesImmediatelyAfterRefresh", this.cacheAfterClick);
            r.put("indexCacheIdentityBefore", this.identityBefore);
            r.put("indexCacheIdentityAfterRefresh", this.identityAfterClick);
            r.put("familyIdentitiesBefore", this.famBefore);
            r.put("familyIdentitiesAfter", this.famAfter);
            r.put("slotsAfter", this.after.slots.stream().map(s -> s.toMap(true)).toList());
            r.check(
               "refresh button widget located and clicked",
               this.button != null,
               this.button == null ? "not found; candidates=" + VisualEditorAudit.widgetCandidatesJson() : this.button.toMap()
            );
            r.check(
               "visual source unchanged by refresh",
               this.before.source.equals(this.after.source),
               "diff=" + VisualEditorAudit.diffMap(this.before.source, this.after.source)
            );
            r.check("resource slots still observable after refresh", !this.after.slots.isEmpty(), "count=" + this.after.slots.size());
            boolean familySignal = !this.famBefore.equals(this.famAfter);
            boolean versionSignal = !this.signalsBefore.equals(this.signalsAfter);
            boolean cacheSignal = this.cacheBefore > 0 && this.cacheAfterClick >= 0 && this.cacheAfterClick < this.cacheBefore;
            boolean identitySignal = !this.identityBefore.isEmpty()
               && !this.identityAfterClick.isEmpty()
               && !this.identityBefore.equals(this.identityAfterClick);
            r.check(
               "index rebuild observable via version, membership/identity or rebuilt resolution cache objects",
               familySignal || versionSignal || cacheSignal || identitySignal,
               "versionSignal="
                  + versionSignal
                  + " familySignal="
                  + familySignal
                  + " cacheSignal="
                  + cacheSignal
                  + " identitySignal="
                  + identitySignal
                  + " cacheBefore="
                  + this.cacheBefore
                  + " cacheAfterClick="
                  + this.cacheAfterClick
            );
            return !VisualEditorAudit.snap("visual-index-refreshed") ? null : r;
         }
      }
   }

   private static final class ReopenVisualAfterSaveTask extends VisualEditorAudit.Task {
      int settle;
      VisualEditorAudit.WidgetInfo button;

      ReopenVisualAfterSaveTask() {
         super("visual-reopen-after-world-menu-reopen", "Reopen FactoryVisualScreen after save/reopen and verify visual source equals saved edited code", 800);
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            this.note = "locating visual button on reopened editor";
            if (VisualEditorAudit.mc.screen == null || !VisualEditorAudit.mc.screen.getClass().getSimpleName().equals("FactoryEditorScreen")) {
               return null;
            } else if (VisualEditorAudit.lastEditedSource.isEmpty()) {
               return VisualEditorAudit.Result.fail("no edited source recorded");
            } else {
               this.button = VisualEditorAudit.findWidget("open");
               if (this.button == null) {
                  return VisualEditorAudit.Result.fail("visual button not found on reopened editor; candidates=" + VisualEditorAudit.widgetCandidatesJson());
               } else {
                  rightClickGear(this.button);
                  this.phase = 1;
                  this.settle = 0;
                  return null;
               }
            }
         } else if (!VisualEditorAudit.ensureVisualTick()) {
            return null;
         } else if (++this.settle < 8) {
            return null;
         } else {
            VisualEditorAudit.State state = VisualEditorAudit.captureState();
            VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
            r.put("clickedWidget", this.button.toMap());
            r.put("visualSourceSha256", VisualEditorAudit.sha256(state.source));
            r.put("savedEditedSha256", VisualEditorAudit.sha256(VisualEditorAudit.lastEditedSource));
            r.put("visualStatus", state.status);
            r.put("slots", state.slots.stream().map(s -> s.toMap(true)).toList());
            r.check(
               "FactoryVisualScreen reopened from persisted editor",
               VisualEditorAudit.isVisualScreen(VisualEditorAudit.mc.screen),
               VisualEditorAudit.mc.screen == null ? "null" : VisualEditorAudit.mc.screen.getClass().getName()
            );
            r.check(
               "visual source equals persisted edited code verbatim",
               state.source.equals(VisualEditorAudit.lastEditedSource),
               "diff=" + VisualEditorAudit.diffMap(VisualEditorAudit.lastEditedSource, state.source)
            );
            r.check(
               "reopened visual model still contains comments/newlines",
               state.source.contains("# 行尾注释：铁锭") && state.source.endsWith("\n"),
               "length=" + state.source.length()
            );
            return !VisualEditorAudit.snap("visual-reopened-after-save") ? null : r;
         }
      }
   }

   private static final class Result {
      boolean passed = true;
      String failure = "";
      final List<String> assertions = new ArrayList<>();
      final Map<String, Object> actual = new LinkedHashMap<>();

      static VisualEditorAudit.Result ok() {
         return new VisualEditorAudit.Result();
      }

      static VisualEditorAudit.Result fail(String why) {
         VisualEditorAudit.Result r = new VisualEditorAudit.Result();
         r.passed = false;
         r.failure = why == null ? "failed" : why;
         return r;
      }

      VisualEditorAudit.Result check(String name, boolean ok, Object detail) {
         this.assertions.add((ok ? "PASS " : "FAIL ") + name + (detail == null ? "" : " | " + detail));
         if (!ok) {
            this.passed = false;
            if (this.failure.isEmpty()) {
               this.failure = name + (detail == null ? "" : " (" + detail + ")");
            }
         }

         return this;
      }

      VisualEditorAudit.Result put(String key, Object value) {
         this.actual.put(key, value);
         return this;
      }
   }

   private static final class ReturnBaselineTask extends VisualEditorAudit.Task {
      String visualBefore = "";
      VisualEditorAudit.WidgetInfo button;
      VisualEditorAudit.Result pendingResult;
      int settle;

      ReturnBaselineTask() {
         super("return-code-baseline-lossless", "Click return-to-code and compare FactoryEditorScreen text with visual source", 700);
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            this.note = "locating return-to-code button on visual screen";
            if (!VisualEditorAudit.isVisualScreen(VisualEditorAudit.mc.screen)) {
               return null;
            } else {
               this.visualBefore = VisualEditorAudit.readVisualSource();
               this.button = VisualEditorAudit.findWidget("code");
               if (this.button == null) {
                  VisualEditorAudit.Result r = VisualEditorAudit.Result.fail("return-to-code button not found on FactoryVisualScreen");
                  r.put("widgetCandidates", VisualEditorAudit.widgetCandidatesJson());
                  r.put("screenApi", VisualEditorAudit.screenApiInfo(VisualEditorAudit.mc.screen));
                  return r;
               } else {
                  VisualEditorAudit.clickWidget(this.button);
                  this.phase = 1;
                  return null;
               }
            }
         } else {
            this.note = "waiting FactoryEditorScreen after return-to-code click";
            boolean editor = VisualEditorAudit.mc.screen != null && VisualEditorAudit.mc.screen.getClass().getSimpleName().equals("FactoryEditorScreen");
            if (!editor) {
               return age > 100 ? VisualEditorAudit.Result.fail("return-to-code did not reopen FactoryEditorScreen") : null;
            } else if (++this.settle < 8) {
               return null;
            } else {
               String value = VisualEditorAudit.editorValue();
               VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
               r.put("clickedWidget", this.button.toMap());
               r.put("visualSourceSha256", VisualEditorAudit.sha256(this.visualBefore));
               r.put("editorSha256", VisualEditorAudit.sha256(value));
               r.put("editorLengthUtf16", value.length());
               r.put("editorEndsWithNewline", value.endsWith("\n"));
               r.put("editorValue", value);
               r.check("returned to FactoryEditorScreen", editor, VisualEditorAudit.mc.screen.getClass().getName());
               r.check(
                  "code text equals visual source verbatim", value.equals(this.visualBefore), "diff=" + VisualEditorAudit.diffMap(this.visualBefore, value)
               );
               r.check(
                  "returned text equals original seed verbatim",
                  value.equals(
                     SEED_CODE
                  ),
                  "sha=" + VisualEditorAudit.sha256(value)
               );
               return !VisualEditorAudit.snap("editor-returned-baseline") ? null : r;
            }
         }
      }
   }

   private static final class SaveReopenTask extends VisualEditorAudit.Task {
      int settle;
      int wait;
      String editedSource = "";
      String editorAfterReturn = "";
      String clientMenuCode = "";
      String storedCode = "";
      String reopenedEditor = "";
      VisualEditorAudit.WidgetInfo codeButton;
      VisualEditorAudit.WidgetInfo saveButton;
      CompletableFuture<String> readFuture;
      CompletableFuture<Void> closeFuture;
      CompletableFuture<Void> openFuture;

      SaveReopenTask() {
         super(
            "save-reopen-persists-edited-nested-program",
            "Return to code, click save, close/reopen terminal menu, assert edited nested program/comments persisted verbatim",
            1400
         );
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (VisualEditorAudit.lastEditedSource.isEmpty()) {
               return VisualEditorAudit.Result.fail("no edited source recorded from second legal drag");
            } else {
               this.editedSource = VisualEditorAudit.lastEditedSource;
               this.codeButton = VisualEditorAudit.findWidget("code");
               if (this.codeButton == null) {
                  VisualEditorAudit.Result r = VisualEditorAudit.Result.fail("return-to-code button not found on FactoryVisualScreen");
                  r.put("widgetCandidates", VisualEditorAudit.widgetCandidatesJson());
                  return r;
               } else {
                  VisualEditorAudit.clickWidget(this.codeButton);
                  this.phase = 1;
                  this.settle = 0;
                  return null;
               }
            }
         } else if (this.phase == 1) {
            this.note = "waiting FactoryEditorScreen with edited source";
            if (VisualEditorAudit.mc.screen == null || !VisualEditorAudit.mc.screen.getClass().getSimpleName().equals("FactoryEditorScreen")) {
               return null;
            } else if (++this.settle < 8) {
               return null;
            } else {
               this.editorAfterReturn = VisualEditorAudit.editorValue();
               if (!VisualEditorAudit.snap("editor-after-edit")) {
                  return null;
               } else {
                  this.saveButton = VisualEditorAudit.findWidget("save");
                  if (this.saveButton == null) {
                     return VisualEditorAudit.Result.fail(
                        "save button not found on FactoryEditorScreen; candidates=" + VisualEditorAudit.widgetCandidatesJson()
                     );
                  } else {
                     this.note = "clicking native save button";
                     VisualEditorAudit.clickWidget(this.saveButton);
                     this.phase = 2;
                     this.settle = 0;
                     return null;
                  }
               }
            }
         } else if (this.phase == 2) {
            this.note = "waiting save sync and reading server pattern";
            if (++this.settle < 10) {
               return null;
            } else {
               if (VisualEditorAudit.mc.player.containerMenu instanceof FactoryEditorMenu menu) {
                  this.clientMenuCode = menu.code();
               } else {
                  this.clientMenuCode = "";
               }

               this.readFuture = VisualEditorAudit.runOnServer(p -> {
                  if (VisualEditorAudit.terminalPos == null) {
                     throw new IllegalStateException("terminal position missing");
                  } else if (p.level().getBlockEntity(VisualEditorAudit.terminalPos) instanceof FactoryBlockEntity host) {
                     return FactoryPatternData.get(host.factoryPatterns().getStackInSlot(0)).code();
                  } else {
                     throw new IllegalStateException("terminal block entity missing at " + VisualEditorAudit.terminalPos);
                  }
               });
               this.phase = 3;
               return null;
            }
         } else if (this.phase == 3) {
            this.note = "waiting server pattern read future";
            if (!this.readFuture.isDone()) {
               return null;
            } else {
               this.storedCode = this.readFuture.join();
               this.closeFuture = VisualEditorAudit.runOnServer((net.minecraft.server.level.ServerPlayer p) -> p.closeContainer());
               this.phase = 4;
               this.settle = 0;
               return null;
            }
         } else if (this.phase == 4) {
            this.note = "waiting container close";
            if (!this.closeFuture.isDone()) {
               return null;
            } else if (++this.settle < 8) {
               return null;
            } else {
               this.openFuture = VisualEditorAudit.runOnServer(p -> {
                  p.closeContainer();
                  if (p.level().getBlockEntity(VisualEditorAudit.terminalPos) instanceof FactoryBlockEntity host) {
                     host.openMenu(p, MenuLocators.forBlockEntity(host));
                  } else {
                     throw new IllegalStateException("terminal missing on reopen");
                  }
               });
               this.phase = 5;
               this.settle = 0;
               return null;
            }
         } else if (this.phase == 5) {
            this.note = "waiting reopened FactoryEditorScreen";
            if (!this.openFuture.isDone()) {
               return null;
            } else {
               boolean editor = VisualEditorAudit.mc.screen != null && VisualEditorAudit.mc.screen.getClass().getSimpleName().equals("FactoryEditorScreen");
               if (!editor) {
                  return null;
               } else if (++this.settle < 12) {
                  return null;
               } else {
                  this.reopenedEditor = VisualEditorAudit.editorValue();
                  if (!VisualEditorAudit.snap("editor-reopened-edited")) {
                     return null;
                  } else {
                     VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
                     r.put("clickedReturnWidget", this.codeButton.toMap());
                     r.put("clickedSaveWidget", this.saveButton.toMap());
                     r.put("editedSourceSha256", VisualEditorAudit.sha256(this.editedSource));
                     r.put("editedSourceLengthUtf16", this.editedSource.length());
                     r.put("editedSource", this.editedSource);
                     r.put("editorAfterReturnSha256", VisualEditorAudit.sha256(this.editorAfterReturn));
                     r.put("clientMenuCodeSha256", VisualEditorAudit.sha256(this.clientMenuCode));
                     r.put("serverStoredCodeSha256", VisualEditorAudit.sha256(this.storedCode));
                     r.put("reopenedEditorSha256", VisualEditorAudit.sha256(this.reopenedEditor));
                     r.put("reopenedEditorValue", this.reopenedEditor);
                     r.put("returnDiff", VisualEditorAudit.diffMap(this.editedSource, this.editorAfterReturn));
                     r.put("reopenedDiff", VisualEditorAudit.diffMap(this.editedSource, this.reopenedEditor));
                     r.check(
                        "visual -> code return preserved edited source verbatim",
                        this.editorAfterReturn.equals(this.editedSource),
                        "diff=" + VisualEditorAudit.diffMap(this.editedSource, this.editorAfterReturn)
                     );
                     r.check(
                        "client menu accepted saved code",
                        this.clientMenuCode.equals(this.editedSource),
                        "diff=" + VisualEditorAudit.diffMap(this.editedSource, this.clientMenuCode)
                     );
                     r.check(
                        "server pattern stored edited code verbatim",
                        this.storedCode.equals(this.editedSource),
                        "diff=" + VisualEditorAudit.diffMap(this.editedSource, this.storedCode)
                     );
                     r.check(
                        "reopened terminal editor equals saved edited code verbatim",
                        this.reopenedEditor.equals(this.editedSource),
                        "diff=" + VisualEditorAudit.diffMap(this.editedSource, this.reopenedEditor)
                     );
                     r.check(
                        "saved edited code still retains comments, blank lines and final newline",
                        this.reopenedEditor.contains("# VisualEditorAudit 基线")
                           && this.reopenedEditor.contains("# 行尾注释：铁锭")
                           && this.reopenedEditor.contains("\n\n")
                           && this.reopenedEditor.endsWith("\n"),
                        "length=" + this.reopenedEditor.length()
                     );
                     r.put("reopenedScreen", VisualEditorAudit.mc.screen.getClass().getName());
                     return r;
                  }
               }
            }
         } else {
            return null;
         }
      }
   }

   private static final class Slot {
      Object raw;
      int index;
      String key = "";
      String nodeId = "";
      String path = "";
      String selector = "";
      boolean acceptsItemDrop;
      List<String> familyMembers = List.of();
      String currentMember = "";
      String renderedItemId;
      boolean stackAccessorPresent;
      Rect2i area;
      Map<String, Object> rawState = new LinkedHashMap<>();

      Map<String, Object> toMap(boolean withArea) {
         Map<String, Object> map = new LinkedHashMap<>();
         map.put("index", this.index);
         map.put("key", this.key);
         map.put("selector", this.selector);
         map.put("acceptsItemDrop", this.acceptsItemDrop);
         map.put("familyMembers", new ArrayList<>(this.familyMembers));
         map.put("currentFamilyMember", this.currentMember);
         map.put("renderedItemId", this.renderedItemId);
         map.put("stackAccessorPresent", this.stackAccessorPresent);
         map.put("rawState", this.rawState);
         if (withArea) {
            map.put("area", VisualEditorAudit.rectMap(this.area));
         }

         return map;
      }
   }

   private static final class SmallWindowJeiTask extends VisualEditorAudit.Task {
      int settle;
      double sx;
      double sy;
      int pngW;
      int pngH;
      int smallW;
      int smallH;
      int screenW;
      int screenH;
      Rect2i panel;
      VisualEditorAudit.Result result;

      SmallWindowJeiTask() {
         super("window-small-gui2-jei-visible", "Small window at guiScale=2: real JEI item list visible, entry outside panel, actual screenshot captured", 1000);
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (age < 4) {
               return null;
            } else {
               this.note = "resize window to 960x540 for genuine guiScale=2 (logical 480x270), search JEI iron_ingot";
               VisualEditorAudit.mc.options.guiScale().set(2);

               try {
                  VisualEditorAudit.mc.getWindow().setWindowed(960, 540);
               } catch (Throwable var6) {
                  return VisualEditorAudit.Result.fail("Window.setWindowed failed for small JEI evidence: " + VisualEditorAudit.rootMessage(var6));
               }

               VisualEditorAudit.resizeUi();
               ViewerIdInput.search("jei", VisualEditorAudit.jeiQuery("minecraft:iron_ingot"));
               this.phase = 1;
               this.settle = 0;
               return null;
            }
         } else if (this.phase == 1) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else {
               this.settle++;
               this.note = "waiting JEI list render at small window guiScale=2";
               if (this.settle < 35) {
                  return null;
               } else {
                  boolean list = IdInsertionJeiObserver.isListDisplayed();
                  double[] src = list
                     ? ViewerIdInput.findItem(
                        VisualEditorAudit.mc, "jei", VisualEditorAudit.guiRectForSearch(VisualEditorAudit.mc.screen), "minecraft:iron_ingot"
                     )
                     : null;
                  if (src == null) {
                     if (this.settle > 220) {
                        VisualEditorAudit.Result r = VisualEditorAudit.Result.fail(
                           "JEI item list/item not found at small window guiScale=2 within " + this.settle + " ticks"
                        );
                        r.put("jeiRuntimeReady", IdInsertionJeiObserver.ready());
                        r.put("jeiListDisplayed", IdInsertionJeiObserver.isListDisplayed());
                        r.put("ghostHandlerCount", IdInsertionJeiObserver.ghostHandlerCount(VisualEditorAudit.mc));
                        r.put("window", VisualEditorAudit.windowInfo());
                        r.put("widgetCandidates", VisualEditorAudit.widgetCandidatesJson());
                        VisualEditorAudit.snap("visual-small-gui2-jei-failed");
                        return r;
                     } else {
                        return null;
                     }
                  } else {
                     this.sx = src[0];
                     this.sy = src[1];
                     this.panel = VisualEditorAudit.guiRectForSearch(VisualEditorAudit.mc.screen);
                     this.smallW = VisualEditorAudit.mc.getWindow().getScreenWidth();
                     this.smallH = VisualEditorAudit.mc.getWindow().getScreenHeight();
                     this.screenW = VisualEditorAudit.mc.screen.width;
                     this.screenH = VisualEditorAudit.mc.screen.height;
                     this.note = "capturing small-window guiScale=2 JEI visible screenshot";
                     if (!VisualEditorAudit.snap("visual-small-guiscale2-jei")) {
                        return null;
                     } else {
                        try {
                           int[] wh = VisualEditorAudit.pngSize(VisualEditorAudit.shotDir.resolve("visual-small-guiscale2-jei.png"));
                           this.pngW = wh[0];
                           this.pngH = wh[1];
                        } catch (Throwable var8) {
                           return VisualEditorAudit.Result.fail("small JEI PNG unreadable: " + VisualEditorAudit.rootMessage(var8));
                        }

                        VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
                        r.put("jeiHome", "real JEI runtime ingredient overlay");
                        r.put("jeiRuntimeReady", IdInsertionJeiObserver.ready());
                        r.put("jeiListDisplayed", list);
                        r.put("ghostHandlerCount", IdInsertionJeiObserver.ghostHandlerCount(VisualEditorAudit.mc));
                        r.put("entryPoint", Map.of("x", this.sx, "y", this.sy, "itemId", "minecraft:iron_ingot"));
                        r.put("visualPanelRect", VisualEditorAudit.rectMap(this.panel));
                        r.put(
                           "smallWindow",
                           Map.of("screenWidth", this.smallW, "screenHeight", this.smallH, "logicalWidth", this.screenW, "logicalHeight", this.screenH)
                        );
                        r.put("screenshotPixels", Map.of("width", this.pngW, "height", this.pngH));
                        r.put("originalWindow", Map.of("screenWidth", VisualEditorAudit.originalWindowW, "screenHeight", VisualEditorAudit.originalWindowH));
                        r.put("sourceSha256", VisualEditorAudit.sha256(VisualEditorAudit.readVisualSource()));
                        r.put("screen", VisualEditorAudit.mc.screen == null ? null : VisualEditorAudit.mc.screen.getClass().getName());
                        r.check(
                           "JEI runtime ready and ingredient list displayed in screenshot state",
                           list && IdInsertionJeiObserver.ready(),
                           "list=" + list + " ready=" + IdInsertionJeiObserver.ready()
                        );
                        r.check(
                           "real JEI entry located at on-screen coordinates",
                           this.sx >= 0.0 && this.sy >= 0.0 && this.sx < this.screenW && this.sy < this.screenH,
                           "entry=" + this.sx + "," + this.sy + " screen=" + this.screenW + "x" + this.screenH
                        );
                        r.check(
                           "JEI entry is outside visual panel rectangle (list not covered)",
                           !this.panel.contains((int)this.sx, (int)this.sy),
                           "entry=" + this.sx + "," + this.sy + " panel=" + VisualEditorAudit.rectMap(this.panel)
                        );
                        r.check(
                           "guiScale option is 2 for this screenshot",
                           (Integer)VisualEditorAudit.mc.options.guiScale().get() == 2,
                           VisualEditorAudit.mc.options.guiScale().get()
                        );
                        r.check(
                           "genuine guiScale=2 at 960x540 window (480x270 logical, compact panel leaves JEI room)",
                           (Integer)VisualEditorAudit.mc.options.guiScale().get() == 2
                              && this.screenW == 480
                              && this.screenH == 270
                              && this.smallW == 960
                              && this.smallH == 540,
                           "window="
                              + this.smallW
                              + "x"
                              + this.smallH
                              + " logical="
                              + this.screenW
                              + "x"
                              + this.screenH
                              + " option="
                              + VisualEditorAudit.mc.options.guiScale().get()
                        );
                        r.check("screenshot is real framebuffer pixels", this.pngW > 0 && this.pngH > 0, this.pngW + "x" + this.pngH);
                        r.check(
                           "visual source unchanged while hovering real JEI list",
                           VisualEditorAudit.readVisualSource()
                              .equals(
                                 SEED_CODE
                              ),
                           "diff="
                              + VisualEditorAudit.diffMap(
                                 SEED_CODE,
                                 VisualEditorAudit.readVisualSource()
                              )
                        );
                        this.note = "restoring window size and guiScale=1 after small JEI screenshot";

                        try {
                           VisualEditorAudit.mc.getWindow().setWindowed(VisualEditorAudit.originalWindowW, VisualEditorAudit.originalWindowH);
                        } catch (Throwable var7) {
                        }

                        VisualEditorAudit.mc.options.guiScale().set(1);
                        VisualEditorAudit.resizeUi();
                        this.result = r;
                        this.phase = 2;
                        this.settle = 0;
                        return null;
                     }
                  }
               }
            }
         } else if (!VisualEditorAudit.ensureVisualTick()) {
            return null;
         } else if (++this.settle < 20) {
            return null;
         } else {
            this.result.put("restoredWindow", VisualEditorAudit.windowInfo());
            this.result.put("visualStatusAfterSmallJei", VisualEditorAudit.readVisualStatus());
            return this.result;
         }
      }
   }

   private static final class SmallWindowTask extends VisualEditorAudit.Task {
      int settle;
      Map<String, Object> beforeWindow = new LinkedHashMap<>();
      Map<String, Object> smallWindow = new LinkedHashMap<>();
      Map<String, Object> restoredWindow = new LinkedHashMap<>();
      int smallW;
      int smallH;
      int smallScreenW;
      int smallScreenH;
      int restoredW;
      int restoredH;
      int pngW;
      int pngH;
      List<Map<String, Object>> layoutViolations = new ArrayList<>();
      VisualEditorAudit.State smallState;
      Rect2i resizedPanel;
      double[] firstPlanks;

      SmallWindowTask() {
         super("window-small-layout", "Resize native window small, assert layout bounds and real screenshot size, then restore", 700);
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            if (!VisualEditorAudit.isVisualScreen(VisualEditorAudit.mc.screen)) {
               return null;
            } else {
               this.beforeWindow = VisualEditorAudit.windowInfo();
               this.note = "set guiScale=1 and call Window.setWindowed(640,360) for real small-window layout";
               VisualEditorAudit.mc.options.guiScale().set(1);

               try {
                  VisualEditorAudit.mc.getWindow().setWindowed(640, 360);
               } catch (Throwable var4) {
                  return VisualEditorAudit.Result.fail("Window.setWindowed failed: " + VisualEditorAudit.rootMessage(var4));
               }

               VisualEditorAudit.resizeUi();
               this.phase = 1;
               this.settle = 0;
               return null;
            }
         } else if (this.phase == 1) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 18) {
               return null;
            } else {
               this.smallState = VisualEditorAudit.captureState();
               this.smallWindow = VisualEditorAudit.windowInfo();
               this.smallW = VisualEditorAudit.mc.getWindow().getScreenWidth();
               this.smallH = VisualEditorAudit.mc.getWindow().getScreenHeight();
               this.smallScreenW = VisualEditorAudit.mc.screen.width;
               this.smallScreenH = VisualEditorAudit.mc.screen.height;
               if (this.resizedPanel == null) {
                  this.resizedPanel = VisualEditorAudit.guiRectForSearch(VisualEditorAudit.mc.screen);
                  // Deliberately include the panel in the scan: excluding it would hide an overlapping JEI column.
                  this.firstPlanks = ViewerIdInput.findItem(VisualEditorAudit.mc, "jei", null, "minecraft:oak_planks");
                  NativeIdInput.move(VisualEditorAudit.mc, 4, 4);
                  return null;
               }
               if (!VisualEditorAudit.snap("visual-window-small")) {
                  return null;
               } else {
                  try {
                     int[] wh = VisualEditorAudit.pngSize(VisualEditorAudit.shotDir.resolve("visual-window-small.png"));
                     this.pngW = wh[0];
                     this.pngH = wh[1];
                  } catch (Throwable var6) {
                     return VisualEditorAudit.Result.fail("small window PNG unreadable: " + VisualEditorAudit.rootMessage(var6));
                  }

                  this.layoutViolations = new ArrayList<>();

                  for (VisualEditorAudit.WidgetInfo w : VisualEditorAudit.collectWidgets()) {
                     if (w.visible && (w.w <= 0 || w.h <= 0 || w.x < 0 || w.y < 0 || w.x + w.w > this.smallScreenW || w.y + w.h > this.smallScreenH)) {
                        this.layoutViolations.add(w.toMap());
                     }
                  }

                  this.note = "restoring original window size";

                  try {
                     VisualEditorAudit.mc.getWindow().setWindowed(VisualEditorAudit.originalWindowW, VisualEditorAudit.originalWindowH);
                  } catch (Throwable var5) {
                  }

                  this.phase = 2;
                  this.settle = 0;
                  return null;
               }
            }
         } else if (this.phase == 2) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (++this.settle < 18) {
               return null;
            } else {
               this.restoredWindow = VisualEditorAudit.windowInfo();
               this.restoredW = VisualEditorAudit.mc.getWindow().getScreenWidth();
               this.restoredH = VisualEditorAudit.mc.getWindow().getScreenHeight();
               VisualEditorAudit.mc.options.guiScale().set(1);
               VisualEditorAudit.resizeUi();
               this.phase = 3;
               this.settle = 0;
               return null;
            }
         } else if (this.phase != 3) {
            return null;
         } else if (!VisualEditorAudit.ensureVisualTick()) {
            return null;
         } else if (++this.settle < 12) {
            return null;
         } else {
            VisualEditorAudit.State state = VisualEditorAudit.captureState();
            VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
            r.put("targetWindow", "640x360");
            r.put("visualPanelRect", VisualEditorAudit.rectMap(this.resizedPanel));
            r.put("firstOakPlanks", this.firstPlanks == null ? null : List.of(this.firstPlanks[0], this.firstPlanks[1]));
            r.check("JEI first column follows the resized panel at scale 1",
               this.firstPlanks != null && this.firstPlanks[0] >= this.resizedPanel.getX() + this.resizedPanel.getWidth()
                  && this.firstPlanks[0] < this.smallScreenW && this.firstPlanks[1] < this.smallScreenH,
               "oak=" + java.util.Arrays.toString(this.firstPlanks) + " panel=" + VisualEditorAudit.rectMap(this.resizedPanel));
            r.put("beforeWindow", this.beforeWindow);
            r.put("smallWindow", this.smallWindow);
            r.put("smallScreenWidth", this.smallScreenW);
            r.put("smallScreenHeight", this.smallScreenH);
            r.put("screenshotPixels", Map.of("width", this.pngW, "height", this.pngH));
            r.put("restoredWindow", this.restoredWindow);
            r.put("restoredScreenWidth", this.restoredW);
            r.put("restoredScreenHeight", this.restoredH);
            r.put("layoutViolations", this.layoutViolations);
            r.put("smallWindowSlots", this.smallState.slots.stream().map(s -> s.toMap(true)).toList());
            r.check(
               "native window shrank for small-window layout",
               this.smallW < VisualEditorAudit.originalWindowW || this.smallH < VisualEditorAudit.originalWindowH,
               "original=" + VisualEditorAudit.originalWindowW + "x" + VisualEditorAudit.originalWindowH + " small=" + this.smallW + "x" + this.smallH
            );
            r.check("screenshot is real framebuffer PNG with positive pixels", this.pngW > 0 && this.pngH > 0, this.pngW + "x" + this.pngH);
            r.check("visible widgets remain inside small screen bounds", this.layoutViolations.isEmpty(), "violations=" + this.layoutViolations.size());
            r.check(
               "visual screen active at small size",
               VisualEditorAudit.isVisualScreen(VisualEditorAudit.mc.screen),
               VisualEditorAudit.mc.screen == null ? "null" : VisualEditorAudit.mc.screen.getClass().getName()
            );
            r.check(
               "visual source unchanged by window resize",
               state.source
                  .equals(
                     SEED_CODE
                  ),
               "diff="
                  + VisualEditorAudit.diffMap(
                     SEED_CODE,
                     state.source
                  )
            );
            r.check(
               "640x360 window uses explicit guiScale=1 and 640x360 logical GUI",
               (Integer)VisualEditorAudit.mc.options.guiScale().get() == 1 && this.smallScreenW == 640 && this.smallScreenH == 360 && this.smallState != null,
               "option=" + VisualEditorAudit.mc.options.guiScale().get() + " logical=" + this.smallScreenW + "x" + this.smallScreenH
            );
            r.check(
               "window restored to original size",
               this.restoredW == VisualEditorAudit.originalWindowW && this.restoredH == VisualEditorAudit.originalWindowH,
               "original=" + VisualEditorAudit.originalWindowW + "x" + VisualEditorAudit.originalWindowH + " restored=" + this.restoredW + "x" + this.restoredH
            );
            return !VisualEditorAudit.snap("visual-window-restored") ? null : r;
         }
      }
   }

   private static final class State {
      String source = "";
      String status = "";
      List<VisualEditorAudit.Slot> slots = new ArrayList<>();
      Map<String, Object> stacks = new LinkedHashMap<>();
      Map<String, Object> undo = new LinkedHashMap<>();

      Map<String, Object> toMap(boolean withSlots) {
         Map<String, Object> map = new LinkedHashMap<>();
         map.put("sourceSha256", VisualEditorAudit.sha256(this.source));
         map.put("sourceLengthUtf16", this.source.length());
         map.put("status", this.status);
         map.put("slots", withSlots ? this.slots.stream().map(s -> s.toMap(true)).toList() : this.slots.size());
         map.put("renderedStacks", this.stacks);
         map.put("undoState", this.undo);
         return map;
      }
   }

   private static final class StructureShowcaseTask extends VisualEditorAudit.Task {
      final String[] langs = new String[]{"zh_cn", "en_us"};
      final int[] offsets = new int[]{4, 8, 12, 16, 20, 24};
      CompletableFuture<?> langReload;
      int langIdx;
      int shotIdx;
      int settle;
      String original = "";
      String source = "";

      StructureShowcaseTask() {
         super(
            "structure-showcase-bilingual",
            "Capture zh/en real workspace screenshots at six wheel offsets covering nested while/if/else/action/loop foot",
            1800
         );
      }

      void startLanguage(String lang, boolean reload) {
         VisualEditorAudit.mc.getLanguageManager().setSelected(lang);
         VisualEditorAudit.mc.options.languageCode = lang;
         this.langReload = reload ? VisualEditorAudit.mc.reloadResourcePacks() : null;
         this.phase = 1;
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (age < 4) {
               return null;
            } else {
               this.original = VisualEditorAudit.originalLanguageCode.isEmpty() ? "en_us" : VisualEditorAudit.originalLanguageCode;
               this.source = VisualEditorAudit.readVisualSource();
               this.langIdx = 0;
               this.startLanguage(this.langs[0], true);
               return null;
            }
         } else if (this.phase == 1) {
            this.note = "waiting resource reload for " + this.langs[this.langIdx];
            if (VisualEditorAudit.mc.getOverlay() != null) {
               return null;
            } else if (this.langReload != null && !this.langReload.isDone()) {
               return null;
            } else {
               VisualEditorAudit.resetWorkspaceScrollToTop();
               this.shotIdx = 0;
               this.settle = 0;
               this.phase = 2;
               return null;
            }
         } else if (this.phase == 2) {
            this.note = "scrolling to structure shot " + this.langs[this.langIdx] + " offset " + this.offsets[this.shotIdx];
            int delta = this.offsets[this.shotIdx] - (this.shotIdx == 0 ? 0 : this.offsets[this.shotIdx - 1]);

            for (int i = 0; i < delta; i++) {
               VisualEditorAudit.wheelWorkspace(1.0);
            }

            this.settle = 0;
            this.phase = 3;
            return null;
         } else if (this.phase == 3) {
            if (++this.settle < 6) {
               return null;
            } else if (!VisualEditorAudit.snap("visual-structure-" + this.langs[this.langIdx] + "-s" + this.offsets[this.shotIdx])) {
               return null;
            } else {
               this.shotIdx++;
               if (this.shotIdx < this.offsets.length) {
                  this.phase = 2;
                  return null;
               } else {
                  VisualEditorAudit.resetWorkspaceScrollToTop();
                  this.settle = 0;
                  this.phase = 4;
                  return null;
               }
            }
         } else if (this.phase == 4) {
            if (++this.settle < 4) {
               return null;
            } else {
               this.langIdx++;
               if (this.langIdx < this.langs.length) {
                  this.startLanguage(this.langs[this.langIdx], true);
                  return null;
               } else if (!this.original.equals("en_us")) {
                  this.startLanguage(this.original, true);
                  this.phase = 5;
                  return null;
               } else {
                  this.settle = 0;
                  this.phase = 6;
                  return null;
               }
            }
         } else if (this.phase != 5) {
            if (this.phase == 6) {
               if (++this.settle < 5) {
                  return null;
               } else if (!VisualEditorAudit.ensureVisualTick()) {
                  return null;
               } else {
                  VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
                  r.put("languages", List.of(this.langs));
                  r.put("scrollNotches", Arrays.stream(this.offsets).boxed().toList());
                  r.put("shotCount", this.langs.length * this.offsets.length);
                  r.put("restoredLanguageCode", VisualEditorAudit.mc.options.languageCode);
                  r.put("sourceSha256", VisualEditorAudit.sha256(VisualEditorAudit.readVisualSource()));
                  r.check(
                     "bilingual structure screenshot sweep completed",
                     true,
                     "expected=" + this.langs.length * this.offsets.length + " files visual-structure-*.png"
                  );
                  r.check(
                     "visual source unchanged by scrolling/showcase",
                     VisualEditorAudit.readVisualSource().equals(this.source),
                     VisualEditorAudit.sha256(VisualEditorAudit.readVisualSource())
                  );
                  r.check(
                     "original language restored after showcase",
                     this.original.equals(VisualEditorAudit.mc.options.languageCode),
                     VisualEditorAudit.mc.options.languageCode
                  );
                  return r;
               }
            } else {
               return null;
            }
         } else if (VisualEditorAudit.mc.getOverlay() == null && (this.langReload == null || this.langReload.isDone())) {
            this.settle = 0;
            this.phase = 6;
            return null;
         } else {
            return null;
         }
      }
   }

   private abstract static class Task {
      final String id;
      final String operation;
      final int timeoutTicks;
      int age;
      int phase;
      String note = "starting";
      final Set<String> shots = new LinkedHashSet<>();

      Task(String id, String operation) {
         this(id, operation, 1400);
      }

      Task(String id, String operation, int timeoutTicks) {
         this.id = id;
         this.operation = operation;
         this.timeoutTicks = timeoutTicks;
      }

      abstract VisualEditorAudit.Result tick(int var1) throws Exception;
   }

   private static final class ToVisualTask extends VisualEditorAudit.Task {
      final String shot;
      String editorBefore = "";
      int settle;

      ToVisualTask(String id, String operation, String shot) {
         super(id, operation, 900);
         this.shot = shot;
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            this.note = "locating configuration visual button";
            if (VisualEditorAudit.mc.screen != null && VisualEditorAudit.mc.screen.getClass().getSimpleName().equals("FactoryEditorScreen")) {
               try {
                  this.editorBefore = VisualEditorAudit.editorValue();
               } catch (Throwable var6) {
                  if (age < 500) {
                     return null;
                  }

                  return VisualEditorAudit.Result.fail("editor value unavailable: " + VisualEditorAudit.rootMessage(var6));
               }

               VisualEditorAudit.WidgetInfo button = VisualEditorAudit.findWidget("open");
               if (button == null) {
                  return Result.fail("Missing configuration gear: " + widgetCandidatesJson());
               }
               rightClickGear(button);
               this.phase = 1;
               return null;
            } else {
               return null;
            }
         } else {
            this.note = "waiting FactoryVisualScreen after real button click";
            if (!VisualEditorAudit.isVisualScreen(VisualEditorAudit.mc.screen)) {
               if (age > 120) {
                  VisualEditorAudit.Result r = VisualEditorAudit.Result.fail("FactoryVisualScreen did not open after clicking configuration button");
                  r.put("widgetCandidates", VisualEditorAudit.widgetCandidatesJson());
                  return r;
               } else {
                  return null;
               }
            } else if (++this.settle < 8) {
               return null;
            } else {
               VisualEditorAudit.refreshApiSnapshot();
               VisualEditorAudit.State state = VisualEditorAudit.captureState();
               VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
               r.put("screen", VisualEditorAudit.mc.screen.getClass().getName());
               r.put("visualSourceLengthUtf16", state.source.length());
               r.put("visualSourceSha256", VisualEditorAudit.sha256(state.source));
               r.put("visualStatus", state.status);
               r.put("resourceSlotCount", state.slots.size());
               r.put("slots", state.slots.stream().map(s -> s.toMap(true)).toList());
               r.check(
                  "screen is FactoryVisualScreen",
                  VisualEditorAudit.isVisualScreen(VisualEditorAudit.mc.screen),
                  VisualEditorAudit.mc.screen.getClass().getName()
               );
               r.check(
                  "visualSource equals code editor text verbatim",
                  state.source.equals(this.editorBefore),
                  "editorSha=" + VisualEditorAudit.sha256(this.editorBefore) + " visualSha=" + VisualEditorAudit.sha256(state.source)
               );
               r.check(
                  "comments/blank lines/trailing newline preserved on switch",
                  state.source.contains("# 行尾注释：铁锭") && state.source.contains("\n\n") && state.source.endsWith("\n"),
                  "length=" + state.source.length()
               );
               r.check("resourceSlots() returns non-empty observable slot list", !state.slots.isEmpty(), "count=" + state.slots.size());
               return !VisualEditorAudit.snap(this.shot) ? null : r;
            }
         }
      }
   }

   private static final class UndoTask extends VisualEditorAudit.Task {
      int wait;
      int settle;
      String before = "";
      String after = "";
      String route = "";
      boolean triedButton;

      UndoTask() {
         super("undo-ctrl-z-restores-original", "Send Ctrl+Z (fallback native undo button) after legal drag and assert original text restored", 500);
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         if (this.phase == 0) {
            if (!VisualEditorAudit.ensureVisualTick()) {
               return null;
            } else if (age < 4) {
               return null;
            } else {
               this.before = VisualEditorAudit.readVisualSource();
               if (!VisualEditorAudit.snap("undo-edited-state")) {
                  return null;
               } else {
                  this.note = "sending native Ctrl+Z key handler";
                  VisualEditorAudit.sendUndoKey();
                  this.route = "Ctrl+Z keyPressed";
                  this.phase = 1;
                  this.wait = 0;
                  this.triedButton = false;
                  return null;
               }
            }
         } else {
            this.note = "waiting undo effect (" + this.route + ")";
            this.wait++;
            if (this.wait < 5) {
               return null;
            } else {
               this.after = VisualEditorAudit.readVisualSource();
               if (this.after
                  .equals(
                     SEED_CODE
                  )) {
                  if (!VisualEditorAudit.snap("undo-restored")) {
                     return null;
                  } else {
                     VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
                     r.put("route", this.route);
                     r.put("sourceBeforeUndoSha256", VisualEditorAudit.sha256(this.before));
                     r.put("sourceAfterUndoSha256", VisualEditorAudit.sha256(this.after));
                     r.put(
                        "baselineSha256",
                        VisualEditorAudit.sha256(
                           SEED_CODE
                        )
                     );
                     r.put("undoDiff", VisualEditorAudit.diffMap(this.before, this.after));
                     r.put("slotsAfterUndo", VisualEditorAudit.captureState().slots.stream().map(s -> s.toMap(true)).toList());
                     r.check(
                        "visual source changed by legal drag before undo",
                        !this.before
                           .equals(
                              SEED_CODE
                           ),
                        "sha=" + VisualEditorAudit.sha256(this.before)
                     );
                     r.check(
                        "undo restored original source byte-for-byte",
                        this.after
                           .equals(
                              SEED_CODE
                           ),
                        "diffFromBaseline="
                           + VisualEditorAudit.diffMap(
                              SEED_CODE,
                              this.after
                           )
                     );
                     r.put("visualStatusAfterUndo", VisualEditorAudit.readVisualStatus());
                     return r;
                  }
               } else {
                  if (this.wait >= 12 && !this.triedButton) {
                     VisualEditorAudit.WidgetInfo undoButton = VisualEditorAudit.findWidget("undo");
                     this.triedButton = true;
                     if (undoButton != null) {
                        VisualEditorAudit.clickWidget(undoButton);
                        this.route = "native click on undo button after Ctrl+Z had no effect";
                        this.wait = 0;
                        return null;
                     }
                  }

                  if (this.wait > 80) {
                     VisualEditorAudit.Result r = VisualEditorAudit.Result.fail(
                        "undo did not restore original source; current diff="
                           + VisualEditorAudit.diffMap(
                              SEED_CODE,
                              this.after
                           )
                     );
                     r.put("routeAttempted", this.route);
                     r.put("sourceBeforeUndoSha256", VisualEditorAudit.sha256(this.before));
                     r.put("sourceAfterUndoSha256", VisualEditorAudit.sha256(this.after));
                     r.put("widgetCandidates", VisualEditorAudit.widgetCandidatesJson());
                     VisualEditorAudit.snap("undo-failed-state");
                     return r;
                  } else {
                     return null;
                  }
               }
            }
         }
      }
   }

   private static final class WidgetInfo {
      AbstractWidget widget;
      String label = "";
      String className = "";
      String fieldName = "";
      String origin = "children";
      int x;
      int y;
      int w;
      int h;
      boolean visible;
      boolean active;

      double cx() {
         return this.x + this.w / 2.0;
      }

      double cy() {
         return this.y + this.h / 2.0;
      }

      Map<String, Object> toMap() {
         Map<String, Object> m = new LinkedHashMap<>();
         m.put("label", this.label);
         m.put("class", this.className);
         m.put("fieldName", this.fieldName);
         m.put("origin", this.origin);
         m.put("x", this.x);
         m.put("y", this.y);
         m.put("width", this.w);
         m.put("height", this.h);
         m.put("visible", this.visible);
         m.put("active", this.active);
         return m;
      }
   }

   private static final class WorldTask extends VisualEditorAudit.Task {
      WorldTask() {
         super("world-flat-creative", "Wait for isolated superflat creative singleplayer world", 1200);
      }

      @Override
      VisualEditorAudit.Result tick(int age) throws Exception {
         this.note = "waiting for world overlay/ticks";
         if (VisualEditorAudit.mc.getOverlay() == null && age >= 10) {
            VisualEditorAudit.Result r = VisualEditorAudit.Result.ok();
            boolean integrated = VisualEditorAudit.mc.getSingleplayerServer() != null && VisualEditorAudit.mc.player != null;
            boolean flat = Boolean.getBoolean("ae2lf.probe.flat");
            r.put("integratedServer", integrated);
            r.put("dimension", VisualEditorAudit.mc.level == null ? null : VisualEditorAudit.mc.level.dimension().identifier().toString());
            r.put("isCreative", VisualEditorAudit.mc.player != null && VisualEditorAudit.mc.player.isCreative());
            r.put("flatRequested", flat);
            r.put("flatProperty", System.getProperty("ae2lf.probe.flat"));
            r.put("window", VisualEditorAudit.windowInfo());
            r.check("integrated singleplayer world loaded", integrated, integrated);
            r.check(
               "creative mode",
               VisualEditorAudit.mc.player != null && VisualEditorAudit.mc.player.isCreative(),
               VisualEditorAudit.mc.player != null && VisualEditorAudit.mc.player.isCreative()
            );
            r.check("superflat preset requested by harness", flat, flat);
            return !VisualEditorAudit.snap("world-flat-creative") ? null : r;
         } else {
            return null;
         }
      }
   }
}

