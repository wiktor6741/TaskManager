package model;

import dao.CategoryDAO;
import dao.TaskDAO;
import util.OperationMode;
import util.ValidationResult;

import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.*;

import static util.OperationMode.CATEGORY_EDIT;
import static util.OperationMode.TASK_EDIT;

public class TaskService {
    private List<Task> tasks;
    private final Map<Integer, Category> categories = new HashMap<>();
    private final TaskDAO taskDAO;
    private final CategoryDAO categoryDAO;
    private Category currentViewedCategory;

    public TaskService(Connection conn) {
        this.taskDAO = new TaskDAO(conn);
        this.categoryDAO = new CategoryDAO(conn);
        tasks = taskDAO.getActiveTasks();
        for (Category category : categoryDAO.getAllCategories()){
            categories.put(category.getId(), category);
        }
    }

    public Category getTaskCategory(Task task){
        return categories.get(task.getCategoryID());
    }

    public void toggleCategory(Integer id) {
        if (!categories.containsKey(id)) {
            throw new RuntimeException("no such index in categories");
        }
        Category category = categories.get(id);
        tasks = taskDAO.getCategoryTasks(category.getId());
        currentViewedCategory = category;
    }

    public void addTask(Task task) {
        taskDAO.addTask(task);
        if (currentViewedCategory == null || (task.getCategoryID() != null && task.getCategoryID() == currentViewedCategory.getId())) {
            tasks.add(task);
        }
    }

    public void getAllTasks(){
        currentViewedCategory = null;
        tasks = taskDAO.getActiveTasks();
    }

    public void deleteTask(Task task) {
        taskDAO.deleteTask(task.getId());
        if (currentViewedCategory == null || task.getCategoryID() == currentViewedCategory.getId()) {
            tasks.remove(task);
        }
    }

    public void completeTask(Task task) {
        taskDAO.completeTask(task.getId());
        if (currentViewedCategory == null || task.getCategoryID() == currentViewedCategory.getId()) {
            tasks.remove(task);
        }
    }

    public void addCategory(Category category) {
        categoryDAO.addCategory(category);
        categories.put(category.getId(), category);
    }

    public void deleteCategory(Category category){
        categoryDAO.deleteCategory(category.getId());
        categories.remove(category.getId());
        // reload only after deleting, so the tasks no longer carry the deleted category id
        if (currentViewedCategory == null || currentViewedCategory == category){
            getAllTasks();
        }
    }

    public void editCategory(Category category){
        categoryDAO.updateCategory(category);
    }

    public void editTask(Task task){
        taskDAO.updateTask(task);
    }

    public void sortByDeadline(){
        tasks.sort(
                Comparator.comparing(Task::getDeadline, Comparator.nullsLast(LocalDateTime::compareTo))
        );
    }

    public void sortByPriority() {
        tasks.sort(Comparator.comparing(Task::getPriority, Comparator.nullsLast(Comparator.reverseOrder())));

    }

    public void sortByPriorityAndDeadline() {
        tasks.sort(
                Comparator.comparing(Task::getPriority, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(Task::getDeadline, Comparator.nullsLast(LocalDateTime::compareTo))
        );
    }

    public void sortByDeadlineAndPriority() {
        tasks.sort(
                Comparator.comparing(Task::getDeadline, Comparator.nullsLast(LocalDateTime::compareTo))
                        .thenComparing(
                                Task::getPriority,
                                Comparator.nullsLast(Comparator.reverseOrder()) // Dodano nullsLast!
                        )
        );
    }

    public List<Task> getTasks(){
        return tasks;
    }

    public List<Category> getCategoryList(){
        return new ArrayList<>(categories.values());
    }

    public ValidationResult validateTask(Task task, OperationMode mode){
        if (task.getName().length() > 30 || task.getName().length() < 1){
            return new ValidationResult(false, "Name should be between 1 and 30 characters");
        }

        if (task.getGoalEndTime() != null && task.getGoalEndTime().isBefore(LocalDateTime.now())){
            return new ValidationResult(false, "Goal end time cannot be in the past");
        }

        if (task.getDeadline() != null && task.getDeadline().isBefore(LocalDateTime.now())){
            return new ValidationResult(false, "Deadline cannot be in the past");
        }

        if (task.getDeadline() != null && task.getGoalEndTime() != null && task.getDeadline().isBefore(task.getGoalEndTime())){
            return new ValidationResult(false, "Deadline cannot be before goal finish time");
        }

        for (Task t : taskDAO.getActiveTasks()){
            if (mode == TASK_EDIT && task.getId() == t.getId()){
                continue;
            }
            if (task.getName().equals(t.getName())) return new ValidationResult(false, "There already exists task " + task.getName());
        }

        return new ValidationResult(true, "ok");
    }

    public ValidationResult validateCategory(Category category, OperationMode mode){
        if (category.getName().length() > 20 || category.getName().length() < 1){
            return new ValidationResult(false, "Name should be less than 20 characters and at least 1 character");
        }

        for (Category c : categoryDAO.getAllCategories()){
            if (mode == CATEGORY_EDIT && category.getId() == c.getId()) continue;
            if (c.getName().equals(category.getName())){
                return new ValidationResult(false, "There already exists category" + c.getName());
            }
        }

        return new ValidationResult(true, "ok");
    }
}
