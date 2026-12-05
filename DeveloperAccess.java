import java.util.Arrays;

/** Local role selection with a password supplied only by the launch environment. */
final class DeveloperAccess {
    enum Role { VISITOR, PLAYER, DEVELOPER }

    private static final String ACCOUNT = "Worthy";
    private static final String PASSWORD_SETTING = "DKU_DEVELOPER_PASSWORD";

    private DeveloperAccess() { }

    static boolean configured() {
        String secret = System.getenv(PASSWORD_SETTING);
        return secret != null && !secret.isEmpty();
    }

    static boolean accepts(String account, char[] password) {
        try {
            String expected = System.getenv(PASSWORD_SETTING);
            if (!ACCOUNT.equals(account.strip()) || expected == null || expected.isEmpty()) return false;
            int difference = password.length ^ expected.length();
            for (int i = 0; i < Math.min(password.length, expected.length()); i++) {
                difference |= password[i] ^ expected.charAt(i);
            }
            return difference == 0;
        } finally {
            Arrays.fill(password, '\0');
        }
    }
}
