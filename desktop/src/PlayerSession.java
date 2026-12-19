import java.nio.file.Path;

/** The identity and save directory belong to one game instance for its whole lifetime. */
record PlayerSession(DeveloperAccess.Role role, LocalProfiles.Profile profile) {
    PlayerSession {
        if ((role == DeveloperAccess.Role.PLAYER) != (profile != null)) {
            throw new IllegalArgumentException("A player session requires a local profile");
        }
    }

    static PlayerSession legacy(DeveloperAccess.Role role) { return new PlayerSession(role, null); }

    static PlayerSession player(LocalProfiles.Profile profile) {
        return new PlayerSession(DeveloperAccess.Role.PLAYER, profile);
    }

    static Path root() { return Path.of(System.getProperty("user.home"), ".dku-explorer"); }

    Path map() {
        if (profile != null) return profile.directory().resolve("save.properties");
        return root().resolve(role == DeveloperAccess.Role.DEVELOPER ? "developer-save.properties" : "save.properties");
    }

    Path journal() {
        return map().resolveSibling(role == DeveloperAccess.Role.DEVELOPER
                ? "developer-companion.properties" : "companion.properties");
    }

    CampusCommunityService community() {
        var shared = new CampusCommunityRepository(root().resolve("campus-community.properties"));
        return new CampusCommunityService(shared, profile == null ? null
                : new CampusCommunityRepository(profile.directory().resolve("private-calendar.properties")));
    }
}
