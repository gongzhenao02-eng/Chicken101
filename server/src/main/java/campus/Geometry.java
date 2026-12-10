package campus;

import java.util.Map;

public interface Geometry {
    Map<String, Map<String, String>> defaults();

    void validate(Map<String, Map<String, String>> actors);

    java.util.List<Map<String, Object>> readDesktopArchive(String content)
            throws java.io.IOException;
}
