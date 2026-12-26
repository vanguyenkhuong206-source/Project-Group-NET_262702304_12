package Database;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public class RoomRepository {

    // === 4 HÀM STUB GIAI ĐOẠN 1 (GĐ2 MỤC 3.2 SẼ ĐIỀN SQL) ===
    public boolean saveRoom(String roomId, String roomName, String creator, String membersCsv) {
        return false;
    }

    public List> getAllRooms() {
        return Collections.emptyList();
    }

    public boolean updateRoomMembers(String roomId, String membersCsv) {
        return false;
    }

    public boolean deleteRoom(String roomId) {
        return false;
    }
}
package Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RoomRepository {

    public boolean saveRoom(String roomId, String roomName, String creator, String membersCsv) {
        String sql = """
                MERGE rooms AS target
                USING (SELECT ? AS room_id) AS src
                ON target.room_id = src.room_id
                WHEN MATCHED THEN
                    UPDATE SET room_name = ?, creator = ?, members_csv = ?
                WHEN NOT MATCHED THEN
                    INSERT (room_id, room_name, creator, members_csv)
                    VALUES (?, ?, ?, ?);
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, roomId);
            ps.setString(2, roomName);
            ps.setString(3, creator);
            ps.setString(4, membersCsv);
            ps.setString(5, roomId);
            ps.setString(6, roomName);
            ps.setString(7, creator);
            ps.setString(8, membersCsv);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public List> getAllRooms() {
        String sql = "SELECT room_id, room_name, creator, members_csv FROM rooms ORDER BY room_id ASC";
        List> rooms = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, String> row = new HashMap<>();
                row.put("roomId", rs.getString("room_id"));
                row.put("roomName", rs.getString("room_name"));
                row.put("creator", rs.getString("creator"));
                row.put("membersCsv", rs.getString("members_csv"));
                rooms.add(row);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return rooms;
    }

    public boolean updateRoomMembers(String roomId, String membersCsv) {
        String sql = "UPDATE rooms SET members_csv = ? WHERE room_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, membersCsv);
            ps.setString(2, roomId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean deleteRoom(String roomId) {
        String sql = "DELETE FROM rooms WHERE room_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, roomId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}