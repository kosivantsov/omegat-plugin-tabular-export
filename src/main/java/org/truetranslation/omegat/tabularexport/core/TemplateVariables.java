package org.truetranslation.omegat.tabularexport.core;

import org.omegat.core.data.ProjectProperties;
import org.truetranslation.omegat.tabularexport.Messages;

import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

public final class TemplateVariables {
    public static final class VariableInfo {
        public final String token;
        public final String description;
        public final String value;

        public VariableInfo(String token, String description, String value) {
            this.token = token;
            this.description = description;
            this.value = value;
        }
    }

    private TemplateVariables() {
    }

    public static Map<String, VariableInfo> build(ProjectProperties props, boolean includeRange, String range, String rangeLz) {
        Map<String, VariableInfo> map = new LinkedHashMap<>();
        String projectName = props != null ? Paths.get(props.getProjectRoot()).getFileName().toString() : "";
        String srcLang = props != null ? props.getSourceLanguage().getLanguage() : "";
        String tgtLang = props != null ? props.getTargetLanguage().getLanguage() : "";
        String srcLangCode = props != null ? props.getSourceLanguage().getLanguageCode() : "";
        String tgtLangCode = props != null ? props.getTargetLanguage().getLanguageCode() : "";
        LocalDateTime now = LocalDateTime.now();

        put(map, "${projectName}", "vars.desc.projectName", projectName);
        put(map, "${srcLang}", "vars.desc.srcLang", srcLang);
        put(map, "${tgtLang}", "vars.desc.tgtLang", tgtLang);
        put(map, "${srcLangCode}", "vars.desc.srcLangCode", srcLangCode);
        put(map, "${tgtLangCode}", "vars.desc.tgtLangCode", tgtLangCode);
        if (includeRange) {
            put(map, "${range}", "vars.desc.range", range != null ? range : "");
            put(map, "${range_lz}", "vars.desc.rangeLz", rangeLz != null ? rangeLz : "");
        }
        put(map, "${date}", "vars.desc.date", now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        put(map, "${time}", "vars.desc.time", now.format(DateTimeFormatter.ofPattern("HH-mm-ss")));
        put(map, "${timestamp}", "vars.desc.timestamp", now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm")));
        return map;
    }

    private static void put(Map<String, VariableInfo> map, String token, String descKey, String value) {
        map.put(token, new VariableInfo(token, Messages.plain(descKey), value));
    }

    public static String resolve(String template, Map<String, VariableInfo> vars) {
        if (template == null) return "";
        String result = template;
        for (VariableInfo info : vars.values()) {
            result = result.replace(info.token, info.value);
        }
        return result;
    }
}
