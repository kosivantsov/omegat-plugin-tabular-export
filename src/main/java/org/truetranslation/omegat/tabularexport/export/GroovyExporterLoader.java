package org.truetranslation.omegat.tabularexport.export;

import groovy.lang.GroovyShell;
import groovy.lang.Script;
import org.omegat.util.Log;
import org.omegat.util.StaticUtils;
import org.truetranslation.omegat.tabularexport.core.ExportContext;
import org.truetranslation.omegat.tabularexport.model.ExportField;
import org.truetranslation.omegat.tabularexport.model.ExportLayout;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Stream;

public final class GroovyExporterLoader {
    private GroovyExporterLoader() {
    }

    public static List<TabularExporter> loadAll(Path projectRoot) {
        Map<String, TabularExporter> discovered = new LinkedHashMap<>();
        String configDir = StaticUtils.getConfigDir();
        Path globalDir = (configDir != null && !configDir.isEmpty())
            ? Paths.get(configDir, "tabular-export", "exporters")
            : Paths.get(System.getProperty("user.home"), ".omegat", "tabular-export", "exporters");
        scanDir(globalDir, discovered);
        if (projectRoot != null) {
            scanDir(projectRoot.resolve("omegat").resolve("tabular-export").resolve("exporters"), discovered);
        }
        return new ArrayList<>(discovered.values());
    }

    private static void scanDir(Path dir, Map<String, TabularExporter> out) {
        if (!Files.isDirectory(dir)) return;
        try (Stream<Path> stream = Files.list(dir)) {
            stream.filter(p -> p.toString().endsWith(".groovy")).forEach(p -> {
                try {
                    TabularExporter exp = loadScript(p);
                    if (exp != null) out.put(exp.getId(), exp);
                } catch (Throwable t) {
                    Log.log(t);
                }
            });
        } catch (IOException e) {
            Log.log(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static TabularExporter loadScript(Path scriptPath) throws IOException {
        GroovyShell shell = new GroovyShell(GroovyExporterLoader.class.getClassLoader());
        Script script = shell.parse(scriptPath.toFile());
        script.run();
        Object metaObj = script.getBinding().hasVariable("meta") ? script.getBinding().getVariable("meta") : null;
        if (!(metaObj instanceof Map)) return null;
        Map<String, Object> meta = (Map<String, Object>) metaObj;
        String id = Objects.toString(meta.get("id"), scriptPath.getFileName().toString());
        String label = Objects.toString(meta.get("label"), id);
        String ext = Objects.toString(meta.get("extension"), "txt");

        Set<ExportLayout> layouts = EnumSet.noneOf(ExportLayout.class);
        Object layoutsObj = meta.get("layouts");
        if (layoutsObj instanceof Collection) {
            for (Object item : (Collection<?>) layoutsObj) {
                try { layouts.add(ExportLayout.valueOf(item.toString().toUpperCase())); } catch (IllegalArgumentException ignored) {}
            }
        }
        if (layouts.isEmpty()) layouts.add(ExportLayout.FLAT);

        Set<ExportField> supportedFields = parseSupportedFields(meta.get("fields"));
        List<ExporterOption> customOptions = parseCustomOptions(meta.get("options"));
        boolean supportsHeaders = meta.get("headers") == null || Boolean.parseBoolean(String.valueOf(meta.get("headers")));
        boolean supportsEdFilter = meta.get("editorFilter") == null
            || Boolean.parseBoolean(String.valueOf(meta.get("editorFilter")));
        boolean supportsSubs = meta.get("substitutions") == null
            || Boolean.parseBoolean(String.valueOf(meta.get("substitutions")));

        return new TabularExporter() {
            @Override public String getId() { return id; }
            @Override public String getLabel() { return label; }
            @Override public String getExtension() { return ext; }
            @Override public boolean supportsColumnHeaders() { return supportsHeaders; }
            @Override public boolean supportsEditorFilter() { return supportsEdFilter; }
            @Override public Set<ExportLayout> getSupportedLayouts() { return layouts; }
            @Override public Set<ExportField> getSupportedFields() { return supportedFields; }
            @Override public List<ExporterOption> getCustomOptions() { return customOptions; }
            @Override public void export(ExportContext ctx) throws IOException {
                try {
                    script.invokeMethod("export", ctx);
                } catch (Exception e) {
                    String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                    throw new IOException("Groovy exporter failed (" + id + "): " + msg, e);
                }
            }
            @Override public boolean supportsTargetSubstitutions() { return supportsSubs; }
        };
    }

    private static Set<ExportField> parseSupportedFields(Object fieldsObj) {
        if (!(fieldsObj instanceof Collection)) return null;
        Set<ExportField> fields = EnumSet.noneOf(ExportField.class);
        for (Object item : (Collection<?>) fieldsObj) {
            if (item == null) continue;
            String raw = item.toString().trim();
            Optional<ExportField> byKey = ExportField.fromKey(raw);
            if (byKey.isPresent()) {
                fields.add(byKey.get());
            } else {
                try {
                    fields.add(ExportField.valueOf(raw.toUpperCase()));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        //~ return fields.isEmpty() ? null : Collections.unmodifiableSet(fields);
        if (((Collection<?>) fieldsObj).isEmpty()) return Collections.emptySet();
        return fields.isEmpty() ? null : Collections.unmodifiableSet(fields);
    }

    @SuppressWarnings("unchecked")
    private static List<ExporterOption> parseCustomOptions(Object optionsObj) {
        if (!(optionsObj instanceof Collection)) return Collections.emptyList();
        List<ExporterOption> list = new ArrayList<>();
        for (Object item : (Collection<?>) optionsObj) {
            if (!(item instanceof Map)) continue;
            Map<String, Object> m = (Map<String, Object>) item;
            String key = Objects.toString(m.get("key"), "").trim();
            if (key.isEmpty()) continue;
            String typeStr = Objects.toString(m.get("type"), "string").trim().toUpperCase();
            ExporterOption.Type type;
            try {
                type = ExporterOption.Type.valueOf(typeStr);
            } catch (IllegalArgumentException e) {
                type = ExporterOption.Type.STRING;
            }
            String optLabel = Objects.toString(m.get("label"), key);
            String defVal = m.containsKey("default") && m.get("default") != null ? m.get("default").toString() : "";
            List<String> choices = new ArrayList<>();
            Object choicesObj = m.get("choices");
            if (choicesObj instanceof Collection) {
                for (Object c : (Collection<?>) choicesObj) {
                    if (c != null) choices.add(c.toString());
                }
            }
            String visKey = null;
            List<String> visValues = new ArrayList<>();
            Object visObj = m.get("visibleWhen");
            if (visObj instanceof Map) {
                Map<?, ?> vm = (Map<?, ?>) visObj;
                visKey = Objects.toString(vm.get("key"), "").trim();
                if (visKey.isEmpty()) visKey = null;
                Object valsObj = vm.get("values");
                if (valsObj instanceof Collection) {
                    for (Object v : (Collection<?>) valsObj) {
                        if (v != null) visValues.add(v.toString());
                    }
                }
            }
            list.add(new ExporterOption(key, type, optLabel, defVal, choices, visKey, visValues));
        }
        return Collections.unmodifiableList(list);
    }
}
