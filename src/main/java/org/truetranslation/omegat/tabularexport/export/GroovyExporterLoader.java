package org.truetranslation.omegat.tabularexport.export;

import groovy.lang.Binding;
import groovy.lang.GroovyShell;
import groovy.lang.Script;
import org.truetranslation.omegat.tabularexport.core.ExportContext;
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
        scanDir(Paths.get(System.getProperty("user.home"), ".omegat", "tabular-export", "exporters"), discovered);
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
                } catch (Exception ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }

    @SuppressWarnings("unchecked")
    private static TabularExporter loadScript(Path scriptPath) throws IOException {
        GroovyShell shell = new GroovyShell(new Binding());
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

        return new TabularExporter() {
            @Override public String getId() { return id; }
            @Override public String getLabel() { return label; }
            @Override public String getExtension() { return ext; }
            @Override public Set<ExportLayout> getSupportedLayouts() { return layouts; }
            @Override public void export(ExportContext ctx) throws IOException {
                try {
                    script.invokeMethod("export", ctx);
                } catch (Exception e) {
                    throw new IOException("Groovy exporter failed: " + id, e);
                }
            }
        };
    }
}
