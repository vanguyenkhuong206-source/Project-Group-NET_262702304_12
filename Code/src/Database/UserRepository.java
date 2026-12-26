package Database;

import java.util.Collections;
import java.util.Map;

public class UserRepository {

    public boolean register(String username, String password) {
        return false;
    }

    public boolean authenticate(String username, String password) {
        return false;
    }

    public boolean userExists(String username) {
        return false;
    }

    // === STUBS GIAI ĐOẠN 1 CHO TV6 (AVATAR) ===
    public String getAvatarPath(String username) {
        return null;
    }

    public Map<String, String> getAllAvatars() {
        return Collections.emptyMap();
    }

    public boolean saveAvatarPath(String username, String avatarPath) {
        return false;
    }
}