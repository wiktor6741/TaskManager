ALTER TABLE Categories RENAME TO categories_tmp;
ALTER TABLE categories_tmp RENAME TO categories;
ALTER TABLE Routines RENAME TO routines_tmp;
ALTER TABLE routines_tmp RENAME TO routines;
ALTER TABLE RoutineElements RENAME TO routine_elements_tmp;
ALTER TABLE routine_elements_tmp RENAME TO routine_elements;
ALTER TABLE RoutineTimes RENAME TO routine_times_tmp;
ALTER TABLE routine_times_tmp RENAME TO routine_times;
ALTER TABLE Tasks RENAME TO tasks_tmp;
ALTER TABLE tasks_tmp RENAME TO tasks;

ALTER TABLE categories RENAME COLUMN CategoryID TO category_id;
ALTER TABLE categories RENAME COLUMN CategoryName TO category_name;
ALTER TABLE categories RENAME COLUMN Description TO description_tmp;
ALTER TABLE categories RENAME COLUMN description_tmp TO description;

ALTER TABLE routines RENAME COLUMN RoutineID TO routine_id;
ALTER TABLE routines RENAME COLUMN RoutineName TO routine_name;
ALTER TABLE routines RENAME COLUMN WeekCount TO week_count;


ALTER TABLE routine_elements RENAME COLUMN RoutineElementID TO routine_element_id;
ALTER TABLE routine_elements RENAME COLUMN ElementName TO element_name;
ALTER TABLE routine_elements RENAME COLUMN Description TO description_tmp;
ALTER TABLE routine_elements RENAME COLUMN description_tmp TO description;

ALTER TABLE routine_times RENAME COLUMN RoutineID TO routine_id;
ALTER TABLE routine_times RENAME COLUMN RoutineElementID TO routine_element_id;
ALTER TABLE routine_times RENAME COLUMN WeekNum TO week_num;
ALTER TABLE routine_times RENAME COLUMN Weekday TO weekday_tmp;
ALTER TABLE routine_times RENAME COLUMN weekday_tmp TO weekday;
ALTER TABLE routine_times RENAME COLUMN StartTime TO start_time;
ALTER TABLE routine_times RENAME COLUMN EndTime TO end_time;

ALTER TABLE tasks RENAME COLUMN TaskID TO task_id;
ALTER TABLE tasks RENAME COLUMN CategoryID TO category_id;
ALTER TABLE tasks RENAME COLUMN TaskName TO task_name;
ALTER TABLE tasks RENAME COLUMN Description TO description_tmp;
ALTER TABLE tasks RENAME COLUMN description_tmp TO description;
ALTER TABLE tasks RENAME COLUMN ExpectedDuration TO expected_duration;
ALTER TABLE tasks RENAME COLUMN GoalEndTime TO goal_end_time;
ALTER TABLE tasks RENAME COLUMN Deadline TO deadline_tmp;
ALTER TABLE tasks RENAME COLUMN deadline_tmp TO deadline;
ALTER TABLE tasks RENAME COLUMN Priority TO priority_tmp;
ALTER TABLE tasks RENAME COLUMN priority_tmp TO priority;

ALTER TABLE categories ADD COLUMN created_at TEXT NOT NULL DEFAULT '1970-01-01T00:00:00';
ALTER TABLE categories ADD COLUMN updated_at TEXT NOT NULL DEFAULT '1970-01-01T00:00:00';
ALTER TABLE categories ADD COLUMN deleted_at TEXT DEFAULT NULL;

ALTER TABLE routines ADD COLUMN created_at TEXT NOT NULL DEFAULT '1970-01-01T00:00:00';
ALTER TABLE routines ADD COLUMN updated_at TEXT NOT NULL DEFAULT '1970-01-01T00:00:00';
ALTER TABLE routines ADD COLUMN deleted_at TEXT DEFAULT NULL;
ALTER TABLE routines ADD COLUMN start_date TEXT NOT NULL DEFAULT '1970-01-01T00:00:00';


ALTER TABLE routine_elements ADD COLUMN created_at TEXT NOT NULL DEFAULT '1970-01-01T00:00:00';
ALTER TABLE routine_elements ADD COLUMN updated_at TEXT NOT NULL DEFAULT '1970-01-01T00:00:00';
ALTER TABLE routine_elements ADD COLUMN deleted_at TEXT DEFAULT NULL;

ALTER TABLE routine_times ADD COLUMN created_at TEXT NOT NULL DEFAULT '1970-01-01T00:00:00';
ALTER TABLE routine_times ADD COLUMN updated_at TEXT NOT NULL DEFAULT '1970-01-01T00:00:00';
ALTER TABLE routine_times ADD COLUMN deleted_at TEXT DEFAULT NULL;

ALTER TABLE tasks ADD COLUMN created_at TEXT NOT NULL DEFAULT '1970-01-01T00:00:00';
ALTER TABLE tasks ADD COLUMN updated_at TEXT NOT NULL DEFAULT '1970-01-01T00:00:00';
ALTER TABLE tasks ADD COLUMN deleted_at TEXT DEFAULT NULL;
ALTER TABLE tasks ADD COLUMN completed_at TEXT DEFAULT NULL;


UPDATE categories       SET created_at = strftime('%Y-%m-%dT%H:%M:00', 'now'), updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now');
UPDATE routines         SET created_at = strftime('%Y-%m-%dT%H:%M:00', 'now'), updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now');
UPDATE routine_elements SET created_at = strftime('%Y-%m-%dT%H:%M:00', 'now'), updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now');
UPDATE routine_times    SET created_at = strftime('%Y-%m-%dT%H:%M:00', 'now'), updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now');
UPDATE tasks             SET created_at = strftime('%Y-%m-%dT%H:%M:00', 'now'), updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now');


DROP TABLE IF EXISTS TasksToRoutine;

CREATE TABLE IF NOT EXISTS events (
                                             event_id         INTEGER NOT NULL,
                                             event_name       TEXT NOT NULL,
                                             task_id          INTEGER,
                                             date             TEXT NOT NULL,
                                             start_time       TEXT NOT NULL,
                                             end_time         TEXT NOT NULL,
                                             created_at       TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:00', 'now')),
    updated_at       TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:00', 'now')),
    deleted_at       TEXT,


    PRIMARY KEY (event_id),
    FOREIGN KEY (task_id) REFERENCES tasks(task_id) ON DELETE CASCADE
)
;

CREATE TABLE IF NOT EXISTS event_routine_conflicts (
    event_id    INTEGER NOT NULL,
    routine_id  INTEGER NOT NULL,
    resolution  TEXT NOT NULL CHECK (resolution IN ('EVENT', 'ROUTINE')),
    created_at  TEXT NOT NULL DEFAULT '1970-01-01T00:00:00',
    updated_at  TEXT NOT NULL DEFAULT '1970-01-01T00:00:00',
    deleted_at  TEXT,

    PRIMARY KEY (event_id, routine_id),

    FOREIGN KEY (event_id) REFERENCES events(event_id) ON DELETE CASCADE,
    FOREIGN KEY (routine_id) REFERENCES routines(routine_id) ON DELETE CASCADE
)
;

-- ============================================================
-- Replace inline UNIQUE name constraints with partial unique
-- indexes (unique among non-deleted rows only)
-- ============================================================
PRAGMA foreign_keys = OFF;

-- categories
CREATE TABLE categories_new (
                                category_id   INTEGER PRIMARY KEY,
                                category_name TEXT NOT NULL,
                                description   TEXT,
                                created_at    TEXT NOT NULL DEFAULT '1970-01-01T00:00:00',
                                updated_at    TEXT NOT NULL DEFAULT '1970-01-01T00:00:00',
                                deleted_at    TEXT
);
INSERT INTO categories_new (category_id, category_name, description, created_at, updated_at, deleted_at)
SELECT category_id, category_name, description, created_at, updated_at, deleted_at FROM categories;
DROP TABLE categories;
ALTER TABLE categories_new RENAME TO categories;
CREATE UNIQUE INDEX uq_categories_name_active ON categories (category_name) WHERE deleted_at IS NULL;

-- routines
CREATE TABLE routines_new (
    routine_id   INTEGER PRIMARY KEY,
    routine_name TEXT NOT NULL,
    week_count   INTEGER NOT NULL,
    start_date   TEXT NOT NULL,
    created_at   TEXT NOT NULL DEFAULT '1970-01-01T00:00:00',
    updated_at   TEXT NOT NULL DEFAULT '1970-01-01T00:00:00',
    deleted_at   TEXT
);
INSERT INTO routines_new (routine_id, routine_name, week_count, start_date, created_at, updated_at, deleted_at)
SELECT routine_id, routine_name, week_count, start_date, created_at, updated_at, deleted_at FROM routines;
DROP TABLE routines;
ALTER TABLE routines_new RENAME TO routines;
CREATE UNIQUE INDEX uq_routines_name_active ON routines (routine_name) WHERE deleted_at IS NULL;

-- tasks
CREATE TABLE tasks_new (
                           task_id           INTEGER PRIMARY KEY,
                           category_id       INTEGER,
                           task_name         TEXT NOT NULL,
                           description       TEXT,
                           expected_duration TEXT,
                           goal_end_time     TEXT,
                           deadline          TEXT,
                           priority          INTEGER,
                           created_at        TEXT NOT NULL DEFAULT '1970-01-01T00:00:00',
                           updated_at        TEXT NOT NULL DEFAULT '1970-01-01T00:00:00',
                           deleted_at        TEXT,
                           completed_at      TEXT,

                           FOREIGN KEY (category_id) REFERENCES categories(category_id) ON DELETE SET NULL
);
INSERT INTO tasks_new (task_id, category_id, task_name, description, expected_duration, goal_end_time,
                       deadline, priority, created_at, updated_at, deleted_at, completed_at)
SELECT task_id, category_id, task_name, description, expected_duration, goal_end_time,
       deadline, priority, created_at, updated_at, deleted_at, completed_at FROM tasks;
DROP TABLE tasks;
ALTER TABLE tasks_new RENAME TO tasks;
CREATE UNIQUE INDEX uq_tasks_name_active ON tasks (task_name) WHERE deleted_at IS NULL AND completed_at IS NULL;

PRAGMA foreign_keys = ON;
PRAGMA foreign_key_check;




CREATE TRIGGER trg_categories_updated_at
    AFTER UPDATE ON categories
BEGIN
    UPDATE categories SET updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now') WHERE category_id = NEW.category_id;
END;

CREATE TRIGGER trg_routines_updated_at
    AFTER UPDATE ON routines
BEGIN
    UPDATE routines SET updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now') WHERE routine_id = NEW.routine_id;
END;

CREATE TRIGGER trg_routine_elements_updated_at
    AFTER UPDATE ON routine_elements
BEGIN
    UPDATE routine_elements SET updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now') WHERE routine_element_id = NEW.routine_element_id;
END;

CREATE TRIGGER trg_routine_times_updated_at
    AFTER UPDATE ON routine_times
BEGIN
    UPDATE routine_times SET updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now')
    WHERE routine_id = NEW.routine_id AND week_num = NEW.week_num
      AND weekday = NEW.weekday AND start_time = NEW.start_time;
END;

CREATE TRIGGER trg_tasks_updated_at
    AFTER UPDATE ON tasks
BEGIN
    UPDATE tasks SET updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now') WHERE task_id = NEW.task_id;
END;

CREATE TRIGGER trg_events_updated_at
    AFTER UPDATE ON events
BEGIN
    UPDATE events SET updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now') WHERE event_id = NEW.event_id;
END;

CREATE TRIGGER trg_event_routine_conflicts_at
    AFTER UPDATE ON event_routine_conflicts
BEGIN
    UPDATE event_routine_conflicts SET updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now') WHERE routine_id = NEW.routine_id
                                                                                         AND event_id = NEW.event_id;
END;




CREATE TRIGGER trg_categories_created_at
    AFTER INSERT ON categories
    WHEN NEW.created_at = '1970-01-01T00:00:00'
BEGIN
    UPDATE categories
    SET created_at = strftime('%Y-%m-%dT%H:%M:00', 'now'),
        updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now')
    WHERE category_id = NEW.category_id;
END;

CREATE TRIGGER trg_routines_created_at
    AFTER INSERT ON routines
    WHEN NEW.created_at = '1970-01-01T00:00:00'
BEGIN
    UPDATE routines
    SET created_at = strftime('%Y-%m-%dT%H:%M:00', 'now'),
        updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now')
    WHERE routine_id = NEW.routine_id;
END;

CREATE TRIGGER trg_routine_elements_created_at
    AFTER INSERT ON routine_elements
    WHEN NEW.created_at = '1970-01-01T00:00:00'
BEGIN
    UPDATE routine_elements
    SET created_at = strftime('%Y-%m-%dT%H:%M:00', 'now'),
        updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now')
    WHERE routine_element_id = NEW.routine_element_id;
END;

CREATE TRIGGER trg_routine_times_created_at
    AFTER INSERT ON routine_times
    WHEN NEW.created_at = '1970-01-01T00:00:00'
BEGIN
    UPDATE routine_times
    SET created_at = strftime('%Y-%m-%dT%H:%M:00', 'now'),
        updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now')
    WHERE routine_id = NEW.routine_id
      AND week_num = NEW.week_num
      AND weekday = NEW.weekday
      AND start_time = NEW.start_time;
END;

CREATE TRIGGER trg_tasks_created_at
    AFTER INSERT ON tasks
    WHEN NEW.created_at = '1970-01-01T00:00:00'
BEGIN
    UPDATE tasks
    SET created_at = strftime('%Y-%m-%dT%H:%M:00', 'now'),
        updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now')
    WHERE task_id = NEW.task_id;
END;

CREATE TRIGGER trg_events_created_at
    AFTER INSERT ON events
    WHEN NEW.created_at = '1970-01-01T00:00:00'
BEGIN
    UPDATE events
    SET created_at = strftime('%Y-%m-%dT%H:%M:00', 'now'),
        updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now')
    WHERE event_id = NEW.event_id;
END;

CREATE TRIGGER trg_event_routine_conflicts_created_at
    AFTER INSERT ON event_routine_conflicts
    WHEN NEW.created_at = '1970-01-01T00:00:00'
BEGIN
    UPDATE event_routine_conflicts
    SET created_at = strftime('%Y-%m-%dT%H:%M:00', 'now'),
        updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now')
    WHERE routine_id = NEW.routine_id AND event_id = NEW.event_id;
END;

CREATE TRIGGER trg_routines_soft_delete_cascade
    AFTER UPDATE OF deleted_at ON routines
    WHEN OLD.deleted_at IS NULL AND NEW.deleted_at IS NOT NULL
BEGIN
    UPDATE routine_times
    SET deleted_at = NEW.deleted_at
    WHERE routine_id = NEW.routine_id AND deleted_at IS NULL;

    UPDATE event_routine_conflicts
    SET deleted_at = NEW.deleted_at
    WHERE routine_id = NEW.routine_id AND deleted_at IS NULL;
END;

-- routine_elements -> routine_times
CREATE TRIGGER trg_routine_elements_soft_delete_cascade
    AFTER UPDATE OF deleted_at ON routine_elements
    WHEN OLD.deleted_at IS NULL AND NEW.deleted_at IS NOT NULL
BEGIN
    UPDATE routine_times
    SET deleted_at = NEW.deleted_at
    WHERE routine_element_id = NEW.routine_element_id AND deleted_at IS NULL;
END;

-- events -> event_routine_conflicts
CREATE TRIGGER trg_events_soft_delete_cascade
    AFTER UPDATE OF deleted_at ON events
    WHEN OLD.deleted_at IS NULL AND NEW.deleted_at IS NOT NULL
BEGIN
    UPDATE event_routine_conflicts
    SET deleted_at = NEW.deleted_at
    WHERE event_id = NEW.event_id AND deleted_at IS NULL;
END;

CREATE TRIGGER trg_categories_soft_delete_unlink
    AFTER UPDATE OF deleted_at ON categories
    WHEN OLD.deleted_at IS NULL AND NEW.deleted_at IS NOT NULL
BEGIN
    UPDATE tasks SET category_id = NULL WHERE category_id = NEW.category_id;
END;

CREATE TRIGGER trg_tasks_soft_delete_cascade
    AFTER UPDATE OF deleted_at ON tasks
    WHEN OLD.deleted_at IS NULL AND NEW.deleted_at IS NOT NULL
BEGIN
    UPDATE events
    SET deleted_at = NEW.deleted_at
    WHERE task_id = NEW.task_id AND deleted_at IS NULL;
END;



PRAGMA user_version = 1;