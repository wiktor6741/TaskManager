-- Schema version 2. New databases are created from this file, and older ones are rebuilt into it (see SchemaUpgrade).
-- Databases in use already have this layout, so don't edit it: raise the schema version and add a migration instead.

CREATE TABLE categories (
    category_id   INTEGER PRIMARY KEY,
    category_name TEXT NOT NULL,
    description   TEXT,
    created_at    TEXT NOT NULL DEFAULT '1970-01-01T00:00:00',
    updated_at    TEXT NOT NULL DEFAULT '1970-01-01T00:00:00',
    deleted_at    TEXT
);

CREATE TABLE routines (
    routine_id   INTEGER PRIMARY KEY,
    routine_name TEXT NOT NULL,
    week_count   INTEGER NOT NULL,
    start_date   TEXT NOT NULL,
    created_at   TEXT NOT NULL DEFAULT '1970-01-01T00:00:00',
    updated_at   TEXT NOT NULL DEFAULT '1970-01-01T00:00:00',
    deleted_at   TEXT
);

CREATE TABLE routine_elements (
    routine_element_id INTEGER PRIMARY KEY,
    element_name       TEXT NOT NULL,
    description        TEXT,
    created_at         TEXT NOT NULL DEFAULT '1970-01-01T00:00:00',
    updated_at         TEXT NOT NULL DEFAULT '1970-01-01T00:00:00',
    deleted_at         TEXT DEFAULT NULL
);

CREATE TABLE tasks (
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

CREATE TABLE routine_times (
    routine_id         INTEGER NOT NULL,
    routine_element_id INTEGER NOT NULL,
    week_num           INTEGER NOT NULL,
    weekday            TEXT NOT NULL CHECK (weekday IN ('MON','TUE','WED','THU','FRI','SAT','SUN')),
    start_time         TEXT NOT NULL,
    end_time           TEXT NOT NULL,
    created_at         TEXT NOT NULL DEFAULT '1970-01-01T00:00:00',
    updated_at         TEXT NOT NULL DEFAULT '1970-01-01T00:00:00',
    deleted_at         TEXT DEFAULT NULL,

    PRIMARY KEY (routine_id, week_num, weekday, start_time),

    FOREIGN KEY (routine_id) REFERENCES routines(routine_id) ON DELETE CASCADE,
    FOREIGN KEY (routine_element_id) REFERENCES routine_elements(routine_element_id) ON DELETE CASCADE
);

CREATE TABLE events (
    event_id   INTEGER NOT NULL,
    event_name TEXT NOT NULL,
    task_id    INTEGER,
    date       TEXT NOT NULL,
    start_time TEXT NOT NULL,
    end_time   TEXT NOT NULL,
    created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:00', 'now')),
    updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:00', 'now')),
    deleted_at TEXT,

    PRIMARY KEY (event_id),
    FOREIGN KEY (task_id) REFERENCES tasks(task_id) ON DELETE CASCADE
);

CREATE TABLE event_routine_conflicts (
    event_id   INTEGER NOT NULL,
    routine_id INTEGER NOT NULL,
    resolution TEXT NOT NULL CHECK (resolution IN ('EVENT', 'ROUTINE')),
    created_at TEXT NOT NULL DEFAULT '1970-01-01T00:00:00',
    updated_at TEXT NOT NULL DEFAULT '1970-01-01T00:00:00',
    deleted_at TEXT,

    PRIMARY KEY (event_id, routine_id),

    FOREIGN KEY (event_id) REFERENCES events(event_id) ON DELETE CASCADE,
    FOREIGN KEY (routine_id) REFERENCES routines(routine_id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX uq_categories_name_active ON categories (category_name) WHERE deleted_at IS NULL;

CREATE UNIQUE INDEX uq_routines_name_active ON routines (routine_name) WHERE deleted_at IS NULL;

CREATE UNIQUE INDEX uq_tasks_name_active ON tasks (task_name) WHERE deleted_at IS NULL AND completed_at IS NULL;

CREATE INDEX idx_routinetimes_weekday
    ON routine_times(weekday);

CREATE INDEX idx_routinetimes_routine
    ON routine_times(routine_id);

CREATE TRIGGER trg_categories_created_at
    AFTER INSERT ON categories
    WHEN NEW.created_at = '1970-01-01T00:00:00'
BEGIN
    UPDATE categories
    SET created_at = strftime('%Y-%m-%dT%H:%M:00', 'now'),
        updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now')
    WHERE category_id = NEW.category_id;
END;

CREATE TRIGGER trg_categories_soft_delete_unlink
    AFTER UPDATE OF deleted_at ON categories
    WHEN OLD.deleted_at IS NULL AND NEW.deleted_at IS NOT NULL
BEGIN
    UPDATE tasks SET category_id = NULL WHERE category_id = NEW.category_id;
END;

CREATE TRIGGER trg_categories_updated_at
    AFTER UPDATE ON categories
BEGIN
    UPDATE categories SET updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now') WHERE category_id = NEW.category_id;
END;

CREATE TRIGGER trg_event_routine_conflicts_at
    AFTER UPDATE ON event_routine_conflicts
BEGIN
    UPDATE event_routine_conflicts SET updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now') WHERE routine_id = NEW.routine_id
                                                                                         AND event_id = NEW.event_id;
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

CREATE TRIGGER trg_events_created_at
    AFTER INSERT ON events
    WHEN NEW.created_at = '1970-01-01T00:00:00'
BEGIN
    UPDATE events
    SET created_at = strftime('%Y-%m-%dT%H:%M:00', 'now'),
        updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now')
    WHERE event_id = NEW.event_id;
END;

CREATE TRIGGER trg_events_soft_delete_cascade
    AFTER UPDATE OF deleted_at ON events
    WHEN OLD.deleted_at IS NULL AND NEW.deleted_at IS NOT NULL
BEGIN
    UPDATE event_routine_conflicts
    SET deleted_at = NEW.deleted_at
    WHERE event_id = NEW.event_id AND deleted_at IS NULL;
END;

CREATE TRIGGER trg_events_updated_at
    AFTER UPDATE ON events
BEGIN
    UPDATE events SET updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now') WHERE event_id = NEW.event_id;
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

CREATE TRIGGER trg_routine_elements_soft_delete_cascade
    AFTER UPDATE OF deleted_at ON routine_elements
    WHEN OLD.deleted_at IS NULL AND NEW.deleted_at IS NOT NULL
BEGIN
    UPDATE routine_times
    SET deleted_at = NEW.deleted_at
    WHERE routine_element_id = NEW.routine_element_id AND deleted_at IS NULL;
END;

CREATE TRIGGER trg_routine_elements_updated_at
    AFTER UPDATE ON routine_elements
BEGIN
    UPDATE routine_elements SET updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now') WHERE routine_element_id = NEW.routine_element_id;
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

CREATE TRIGGER trg_routine_times_updated_at
    AFTER UPDATE ON routine_times
BEGIN
    UPDATE routine_times SET updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now')
    WHERE routine_id = NEW.routine_id AND week_num = NEW.week_num
      AND weekday = NEW.weekday AND start_time = NEW.start_time;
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

CREATE TRIGGER trg_routines_updated_at
    AFTER UPDATE ON routines
BEGIN
    UPDATE routines SET updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now') WHERE routine_id = NEW.routine_id;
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

CREATE TRIGGER trg_tasks_soft_delete_cascade
    AFTER UPDATE OF deleted_at ON tasks
    WHEN OLD.deleted_at IS NULL AND NEW.deleted_at IS NOT NULL
BEGIN
    UPDATE events
    SET deleted_at = NEW.deleted_at
    WHERE task_id = NEW.task_id AND deleted_at IS NULL;
END;

CREATE TRIGGER trg_tasks_updated_at
    AFTER UPDATE ON tasks
BEGIN
    UPDATE tasks SET updated_at = strftime('%Y-%m-%dT%H:%M:00', 'now') WHERE task_id = NEW.task_id;
END;
