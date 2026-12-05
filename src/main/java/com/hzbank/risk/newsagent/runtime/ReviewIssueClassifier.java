package com.hzbank.risk.newsagent.runtime;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Distinguishes a successful empty lookup from an operational failure in legacy review payloads.
 */
final class ReviewIssueClassifier {

    private static final Set<String> NO_MATCH_CODES =
            Set.of(
                    "no_match",
                    "no_relation_path",
                    "no_business_relation_path",
                    "no_exposure_records",
                    "entity_not_found");

    private static final Set<String> PATH_TOOLS =
            Set.of("get_relation_path", "get_business_relation_path");

    private static final Pattern LEGACY_EMPTY_PATH =
            Pattern.compile("^(?:[^\\r\\n]*?\\s)?(?:限定)?深度[0-9]*内未找到(?:业务/资金|尽调)?关系路径[。.]?$");

    /** 创建业务对象并返回处理结果。 */
    private ReviewIssueClassifier() {}

    /** 判断当前对象是否满足指定业务条件。 */
    static boolean isNoMatch(String tool, String code, String message) {
        if (!code.isBlank()) {
            // An explicit timeout or other failure code must never be overridden by message text.
            return NO_MATCH_CODES.contains(code.toLowerCase(Locale.ROOT));
        }
        String name = tool.contains("__") ? tool.substring(tool.lastIndexOf("__") + 2) : tool;
        return PATH_TOOLS.contains(name) && LEGACY_EMPTY_PATH.matcher(message.strip()).matches();
    }
}
