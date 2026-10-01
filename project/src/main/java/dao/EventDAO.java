package dao;

import model.Event;
import model.RoutineEvent;
import model.TaskEvent;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class EventDAO {
    private final Connection conn;

    public EventDAO(Connection conn) {
        this.conn = conn;
    }

    public void addEvent(Event event)  {
        if (event instanceof RoutineEvent) {
            throw new IllegalArgumentException("RoutineEvents are computed at runtime and are never persisted");
        }

        String sql = """
                INSERT INTO events (event_name, task_id, date, start_time, end_time)
                VALUES (?, ?, ?, ?)
                """;

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, event.getName());
            if (event instanceof TaskEvent taskEvent) {
                ps.setInt(2, taskEvent.getTaskId());
            } else {
                ps.setNull(2, Types.INTEGER);
            }
            ps.setString(3, event.getDate().toString());
            ps.setString(4, event.startTime().toString());
            ps.setString(5, event.endTime().toString());

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    event.setId(keys.getInt(1));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void updateEvent(Event event) {
        if (event instanceof RoutineEvent) {
            throw new IllegalArgumentException("RoutineEvents are computed at runtime and are never persisted");
        }

        String sql = """
                UPDATE events
                SET event_name = ?, task_id = ?, date = ?, start_time = ?, end_time = ?
                WHERE event_id = ?
                """;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, event.getName());
            if (event instanceof TaskEvent taskEvent) {
                ps.setInt(2, taskEvent.getTaskId());
            } else {
                ps.setNull(2, Types.INTEGER);
            }
            ps.setString(3, event.getDate().toString());
            ps.setString(4, event.startTime().toString());
            ps.setString(5, event.endTime().toString());
            ps.setInt(6, event.getId());

            int rowsAffected = ps.executeUpdate();
            if (rowsAffected == 0) {
                throw new IllegalArgumentException("No event found with id " + event.getId());
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public void deleteEvent(Event event) {
        if (event instanceof RoutineEvent) {
            throw new IllegalArgumentException("RoutineEvents are computed at runtime and are never persisted");
        }

        String sql = """
                UPDATE events
                SET deleted_at = strftime('%Y-%m-%dT%H:%M:00', 'now')
                WHERE event_id = ? AND deleted_at IS NULL
                """;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, event.getId());

            int rowsAffected = ps.executeUpdate();
            if (rowsAffected == 0) {
                throw new IllegalArgumentException("No active event found with id " + event.getId());
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    public List<Event> getAllEvents()  {
        String sql = """
                SELECT event_id, event_name, task_id, date, start_time, end_time
                FROM events
                WHERE deleted_at IS NULL
                """;

        List<Event> events = new ArrayList<>();

        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                int eventId = rs.getInt("event_id");
                String name = rs.getString("event_name");
                int taskId = rs.getInt("task_id");
                boolean hasTask = !rs.wasNull();
                LocalDate date = LocalDate.parse(rs.getString("date"));
                LocalTime startTime = LocalTime.parse(rs.getString("start_time"));
                LocalTime endTime = LocalTime.parse(rs.getString("end_time"));

                Event event;
                if (hasTask) {
                    event = new TaskEvent(taskId, name, date, startTime, endTime);
                } else {
                    event = new Event(name, date,  startTime, endTime);
                }
                event.setId(eventId);
                events.add(event);
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }

        return events;
    }
}
