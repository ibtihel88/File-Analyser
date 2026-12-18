# File Analyser (`Mini Project - DAC`)

A JavaFX desktop application structured with an MVC layout for analyzing text files.

## Project Structure

- `pom.xml` — Maven build and dependency configuration
- `.vscode/launch.json` & `.vscode/settings.json` — VS Code launch and workspace settings
- `src/main/java/controller/Main.java` — JavaFX application entry point (`controller.Main`, window title `"File Analyser"`)
- `src/main/java/controller/MainController.java` — UI event handling and controller logic
- `src/main/java/service/TextAnalyzerService.java` — Core text analysis logic
- `src/main/java/model/AnalysisResult.java` — Model representing analysis output
- `src/main/resources/view/main.fxml` — FXML layout loaded at `/view/main.fxml`
- `src/main/resources/styles.css` — Stylesheet loaded at `/styles.css`
- `target/classes/` — Pre-compiled build artifacts present in the archive (refresh with `mvn clean`)

## Prerequisites

- Java JDK (matching the compiler target in `pom.xml`)
- Apache Maven (if building/running via `mvn`)
- JavaFX runtime/SDK (if not already resolved automatically by Maven/IDE)

## Running the Project

### Maven
```bash
mvn clean javafx:run