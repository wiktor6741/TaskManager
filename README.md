# Weekwise

## Description
A desktop to-do app and weekly planner. Organise tasks by category, priority and deadline, build repeating routines, and plan your week in a calendar that combines routines, events and tasks.

![Weekly calendar with routine elements, events and task events](docs/images/calendar.png)

## Features

### Tasks
* Add, edit and delete tasks (deleting asks for confirmation), and tick a task off to complete it.
* Give a task a category, a priority from 1 to 5, a goal finish time, a deadline and an expected duration.
* Sort by **Priority**, **Deadline**, **Priority → Deadline** or **Deadline → Priority**.
* See how urgent a deadline is from the colour of its clock icon:

  | Colour | Time left |
  |---|---|
  | Green | 7 days or more |
  | Orange | Less than 7 days |
  | Red | Less than 2 days |
  | Black | Overdue |

* Input is validated: task names must be unique and 1–30 characters long, new or edited dates cannot be in the past, and a deadline cannot be earlier than the goal finish time.

![Task list and task details](docs/images/tasks.png)

### Categories
* Add, edit and delete categories (names of up to 20 characters) in the **Category Menu**.
* Filter the task list by category.
* Deleting a category keeps its tasks.

### Routines
A routine is a repeating weekly template, such as your university timetable.

* Keep several routines and switch between them.
* Set each routine's name, start date and cycle length (1–10 weeks), so that for example odd and even weeks can differ.
* Create reusable routine elements, such as "Lectures" or "Gym", and rename or delete them.
* Insert an element on a chosen weekday and week, or daily across the whole cycle.
* Click an element in the routine to change its time, day, week or type, or to remove it.
* Elements within one routine cannot overlap.

![Routine editor](docs/images/routine-editor.png)

### Calendar
* View a week at a time, with the selected routine shown together with your events.
* Move between days with the arrows or pick a date. The current time is marked with a line.
* Add, edit and delete one-off events (names of up to 40 characters, times in 5-minute steps).
* Events cannot overlap each other.
* Colours show what each block is: **blue** for routine elements, **green** for events and **orange** for tasks.
* Click a block to see its details. Routine elements are read-only in the calendar.

### Scheduling tasks
* Use **Assign to calendar** on a task to book time for it.
* The calendar entry takes the task's name, and its date and time can be changed later.
* Deleting a task also removes its calendar entries.

![Assigning a task to the calendar](docs/images/assign-to-calendar.png)

### Conflict resolution
When an event or scheduled task overlaps a routine element, the calendar asks which one to keep:

* **Keep event** shows the event and hides the routine elements it overlaps.
* **Keep elements** shows the routine elements and hides the event.

![Conflict prompt](docs/images/conflict-prompt.png)

Each choice applies only to the routine it was made in. You can change it at any time with the **Conflicts** button. If the overlap disappears, the saved choice is removed the next time the calendar checks that routine.

![Changing how conflicts are resolved](docs/images/manage-conflicts.png)

### Data storage
Your data is saved locally in an SQLite database at `.mytodoapp/database.db` in your home directory. Before upgrading a database from an earlier version, the app saves a copy next to it, named `database.db.backup-…`.


## Requirements
* **Java JDK:** 25 or newer

## Getting Started

### Option 1: Using the Pre-built Executable (Recommended)
1. Navigate to the **Releases** section of this repository and, from the latest release, download the JAR for your system. Each JAR only includes the graphics libraries for its own platform.

    | Your system | File |
    |---|---|
    | Windows (x64) | `Weekwise-windows-x64.jar` |
    | Linux (x64) | `Weekwise-linux-x64.jar` |
    | macOS, Apple Silicon | `Weekwise-mac-arm64.jar` |
    | macOS, Intel | `Weekwise-mac-x64.jar` |

    If you are upgrading, back up `.mytodoapp/database.db` in your home directory first.
2. **Running via GUI (Icon):**
    * Double-click the downloaded `.jar` file.
    * **Important:** Ensure that your system's default application for opening `.jar` files is associated with **JDK 25** or newer. 
3. **Running via Terminal:**
    * Open your terminal and verify your Java version:
      ```bash
      java -version
      ```
    * Ensure the output shows version 25 or higher. Then run:
      ```bash
      java -jar Weekwise-<your-platform>.jar
      ```
      
### Option 2: Build the binary yourself

1. Clone the repository by running: 
    ```bash
      git clone https://github.com/wiktor6741/Weekwise.git
    ```
2. Navigate to project directory:
    ```bash
      cd Weekwise/project/
   ```

3. Run the build command:
    * **macOS / Linux:** `./gradlew jar`
    * **Windows:** `gradlew.bat jar`

4. `Weekwise.jar` will appear in `build/libs/`. It is built for the platform you run the command on.
    
   
