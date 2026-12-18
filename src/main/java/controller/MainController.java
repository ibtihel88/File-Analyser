package controller;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import model.AnalysisResult;
import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import javafx.geometry.Insets;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import service.TextAnalyzerService;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class MainController implements Initializable {

    @FXML private ListView<String> fileListView;
    @FXML private Button analyzeBtn;
    @FXML private Button addFilesBtn;
    @FXML private Button deleteFilesBtn;
    @FXML private VBox contentArea;
    @FXML private Button clearAllBtn;
    @FXML private Button pauseResumeBtn; 
    
    private ProgressBar globalProgressBar;
    private Label globalStatusLabel;

    private List<File> selectedFiles = new ArrayList<>();
    private TextAnalyzerService analyzerService;
    private ObservableList<AnalysisResult> analysisResults = FXCollections.observableArrayList();
    
    private TableView<AnalysisResult> table;

    private ExecutorService executorService;
    private volatile boolean isAnalysisRunning = false;
    private volatile boolean isPaused = false; 
    private AtomicInteger completedFiles;
    private AtomicInteger successfulFiles;
    private List<Future<?>> futures = new ArrayList<>(); 

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        analyzerService = new TextAnalyzerService();
        int poolSize = Math.max(2, Runtime.getRuntime().availableProcessors() - 1);
        executorService = Executors.newFixedThreadPool(poolSize);
        completedFiles = new AtomicInteger(0);
        successfulFiles = new AtomicInteger(0);
        
        pauseResumeBtn.setVisible(false);
        pauseResumeBtn.setManaged(false);
        
        setupEventHandlers();
        updateFileList();
        showWelcomeScreen();
    }

    private void setupEventHandlers() {
        addFilesBtn.setOnAction(e -> addFiles());
        deleteFilesBtn.setOnAction(e -> deleteSelectedFiles());
        analyzeBtn.setOnAction(e -> analyzeFiles());
        clearAllBtn.setOnAction(e -> clearAllFiles());
        pauseResumeBtn.setOnAction(e -> togglePauseResume()); 
    }

    private void addFiles() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Select Files to Analyze");
        fileChooser.getExtensionFilters().addAll(
            new FileChooser.ExtensionFilter("Text Files", "*.txt"),
            new FileChooser.ExtensionFilter("PDF Files", "*.pdf"),
            new FileChooser.ExtensionFilter("Document Files",  "*.docx")
        );

        List<File> files = fileChooser.showOpenMultipleDialog(getStage());
        if (files != null) {
            selectedFiles.addAll(files);
            updateFileList();
        }
    }

    private void deleteSelectedFiles() {
        int selectedIndex = fileListView.getSelectionModel().getSelectedIndex();
        
        if (selectedIndex >= 0 && selectedIndex < selectedFiles.size()) {
            selectedFiles.remove(selectedIndex);
            
            // Remove corresponding analysis result
            if (selectedIndex < analysisResults.size()) {
                analysisResults.remove(selectedIndex);
            }
            updateFileList();
        }
    }
    
    private void clearAllFiles() {
        if (!selectedFiles.isEmpty()) {
            if (isAnalysisRunning) {
                cancelAnalysis();
            }
            
            selectedFiles.clear();
            analysisResults.clear();
            updateFileList();
            
            pauseResumeBtn.setVisible(false);
            pauseResumeBtn.setManaged(false);
            
            if (globalProgressBar != null) {
                globalProgressBar.setProgress(0);
            }
            if (globalStatusLabel != null) {
                globalStatusLabel.setText("Ready to analyze files");
            }
            
            showWelcomeScreen();
        }
    }

    private void analyzeFiles() {
        if (selectedFiles.isEmpty() || isAnalysisRunning) {
            return;
        }
        
        showResultsTable();
        
        analysisResults.clear();
        completedFiles.set(0);
        successfulFiles.set(0);
        isAnalysisRunning = true;
        isPaused = false; 
        futures.clear(); 
        
        pauseResumeBtn.setVisible(true);
        pauseResumeBtn.setManaged(true);
        pauseResumeBtn.setText("Pause Analysis");
        
        int totalFiles = selectedFiles.size();
        
        analyzeBtn.setDisable(true);
        addFilesBtn.setDisable(true);
        deleteFilesBtn.setDisable(true);
        clearAllBtn.setDisable(true);
        
        for (File file : selectedFiles) {
            analysisResults.add(new AnalysisResult(
                file.getName(), 0, 0, "Waiting...", 0, "None", 0.0
            ));
        }
        
        Platform.runLater(() -> {
            if (globalProgressBar != null) {
                globalProgressBar.setProgress(0);
            }
            if (globalStatusLabel != null) {
                globalStatusLabel.setText("Starting concurrent analysis of " + totalFiles + " files...");
            }
        });
        
        for (int i = 0; i < totalFiles; i++) {
            final int index = i;
            final File currentFile = selectedFiles.get(i);
            
            Future<?> future = executorService.submit(() -> {
                try {
                    while (isPaused) {
                        try {
                            Thread.sleep(100);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            return;
                        }
                    }
                    
                    Platform.runLater(() -> {
                        if (index < analysisResults.size()) {
                            AnalysisResult result = analysisResults.get(index);
                            result.setProgress(0.2); 
                            result.setTopFreqWords("Processing...");
                        }
                    });
                    
                    AnalysisResult result = analyzerService.analyzeFile(currentFile);
                    
                    Platform.runLater(() -> {
                        if (index < analysisResults.size()) {
                            analysisResults.set(index, new AnalysisResult(
                                result.getFileName(),
                                result.getWordCount(),
                                result.getUniqueWords(),
                                result.getTopFreqWords(),
                                result.getNumberCount(),
                                result.getOnceOccurringWords(),
                                1.0 
                            ));
                            
                            if (table != null) {
                                table.refresh();
                            }
                        }
                    });
                    
                    successfulFiles.incrementAndGet();
                    
                } catch (Exception e) {
                    Platform.runLater(() -> {
                        if (index < analysisResults.size()) {
                            AnalysisResult errorResult = new AnalysisResult(
                                currentFile.getName(), 
                                0, 
                                0, 
                                "Error: " + e.getMessage(), 
                                0, 
                                "None", 
                                -1.0 
                            );
                            analysisResults.set(index, errorResult);
                        }
                    });
                    e.printStackTrace();
                } finally {
                    int completed = completedFiles.incrementAndGet();
                    double progress = (double) completed / totalFiles;
                    
                    Platform.runLater(() -> {
                        if (globalProgressBar != null) {
                            globalProgressBar.setProgress(progress);
                        }
                        
                        if (globalStatusLabel != null) {
                            if (completed == totalFiles) {
                                isAnalysisRunning = false;
                                analyzeBtn.setDisable(false);
                                addFilesBtn.setDisable(false);
                                deleteFilesBtn.setDisable(false);
                                clearAllBtn.setDisable(false);
                                
                                pauseResumeBtn.setVisible(false);
                                pauseResumeBtn.setManaged(false);
                                
                                globalStatusLabel.setText(
                                    "Analysis complete! " + 
                                    successfulFiles.get() + "/" + totalFiles + " files successful"
                                );
                            } else {
                                String status = isPaused ? "Paused" : "Processing";
                                globalStatusLabel.setText(
                                    status + ": " + completed + "/" + totalFiles + 
                                    " files (" + successfulFiles.get() + " successful)"
                                );
                            }
                        }
                    });
                }
            });
            
            futures.add(future); 
        }
    }

    private void togglePauseResume() {
        if (isPaused) {
            isPaused = false;
            pauseResumeBtn.setText("Pause Analysis");
            
            Platform.runLater(() -> {
                if (globalStatusLabel != null) {
                    globalStatusLabel.setText("Analysis resumed...");
                }
            });
        } else {
            isPaused = true;
            pauseResumeBtn.setText("Resume Analysis");
            
            Platform.runLater(() -> {
                if (globalStatusLabel != null) {
                    globalStatusLabel.setText("Analysis paused...");
                }
            });
        }
    }

    private void cancelAnalysis() {
        isAnalysisRunning = false;
        isPaused = false;
        
        for (Future<?> future : futures) {
            if (!future.isDone() && !future.isCancelled()) {
                future.cancel(true);
            }
        }
        futures.clear();
        
        analyzeBtn.setDisable(false);
        addFilesBtn.setDisable(false);
        deleteFilesBtn.setDisable(false);
        clearAllBtn.setDisable(false);
        
        pauseResumeBtn.setVisible(false);
        pauseResumeBtn.setManaged(false);
        
        Platform.runLater(() -> {
            if (globalProgressBar != null) {
                globalProgressBar.setProgress(0);
            }
            if (globalStatusLabel != null) {
                globalStatusLabel.setText("Analysis cancelled");
            }
        });
    }

    private void showResultsTable() {
        contentArea.getChildren().clear();
        
        table = new TableView<>();
        table.setItems(analysisResults);
        
        table.setStyle(
            "-fx-background-color: #222226;" +
            "-fx-table-cell-border-color: transparent;" +
            "-fx-table-header-border-color: #5f6063;" +
            "-fx-control-inner-background: #222226;" +
            "-fx-background-insets: 0;" +
            "-fx-padding: 0;" +
            "-fx-fit-to-height: true;" +
            "-fx-pref-height: -1;" +
            "-fx-min-width: -1;" +
            "-fx-pref-width: -1;" +
            "-fx-max-width: Infinity;"
        );
        
        table.setFixedCellSize(40);
        table.prefHeightProperty().bind(
            table.fixedCellSizeProperty().multiply(
                Bindings.size(analysisResults).add(1.01)
            )
        );
        
        table.setMinHeight(100);
        table.setMaxHeight(Region.USE_PREF_SIZE);
        
        table.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        
        int fileCount = selectedFiles.size();
        double baseWidth = Math.max(80, Math.min(150, 1000.0 / Math.max(1, fileCount)));
        
        TableColumn<AnalysisResult, String> nameCol = new TableColumn<>("File Name");
        nameCol.setCellValueFactory(new PropertyValueFactory<>("fileName"));
        nameCol.setPrefWidth(baseWidth * 0.95);
        nameCol.setMinWidth(baseWidth * 0.8);
        nameCol.setStyle("-fx-alignment: CENTER-LEFT;");
        
        TableColumn<AnalysisResult, Integer> wordCol = new TableColumn<>("Word Count");
        wordCol.setCellValueFactory(new PropertyValueFactory<>("wordCount"));
        wordCol.setPrefWidth(baseWidth * 0.8);
        wordCol.setMinWidth(baseWidth * 0.7);
        wordCol.setStyle("-fx-alignment: CENTER;");
        
        TableColumn<AnalysisResult, Integer> numberCol = new TableColumn<>("Number Count");
        numberCol.setCellValueFactory(new PropertyValueFactory<>("numberCount"));
        numberCol.setPrefWidth(baseWidth * 0.9);
        numberCol.setMinWidth(baseWidth * 0.8);
        numberCol.setStyle("-fx-alignment: CENTER;");
        
        TableColumn<AnalysisResult, String> uniqueCol = new TableColumn<>("Unique Words");
        uniqueCol.setCellValueFactory(new PropertyValueFactory<>("uniqueWords"));
        uniqueCol.setPrefWidth(baseWidth * 0.71);
        uniqueCol.setMinWidth(baseWidth * 0.71);
        uniqueCol.setStyle("-fx-alignment: CENTER;");
        
        TableColumn<AnalysisResult, String> onceCol = new TableColumn<>("Words Appearing Once");
        onceCol.setCellValueFactory(new PropertyValueFactory<>("onceOccurringWords"));
        onceCol.setPrefWidth(baseWidth * 1.6);
        onceCol.setMinWidth(baseWidth * 1.5);
        onceCol.setStyle("-fx-alignment: CENTER-LEFT;");
        
        TableColumn<AnalysisResult, String> topCol = new TableColumn<>("Top Frequent Words");
        topCol.setCellValueFactory(new PropertyValueFactory<>("topFreqWords"));
        topCol.setPrefWidth(baseWidth * 1.6);
        topCol.setMinWidth(baseWidth * 1.5);
        topCol.setStyle("-fx-alignment: CENTER-LEFT;");
        
        TableColumn<AnalysisResult, Double> progressCol = new TableColumn<>("Analysis Progress");
        progressCol.setCellValueFactory(new PropertyValueFactory<>("progress"));
        progressCol.setPrefWidth(baseWidth * 1.6);
        progressCol.setMinWidth(baseWidth * 1.5);
        progressCol.setStyle("-fx-alignment: CENTER;");
        
        progressCol.setCellFactory(column -> new TableCell<AnalysisResult, Double>() {
            private final ProgressBar progressBar = new ProgressBar();
            private final Label percentageLabel = new Label();
            private final HBox container = new HBox(8, progressBar, percentageLabel);
            
            {
                container.setAlignment(Pos.CENTER_LEFT);
                progressBar.setPrefWidth(Math.max(80, baseWidth * 1.2));
                progressBar.setPrefHeight(18);
                percentageLabel.setStyle("-fx-text-fill: white; -fx-font-size: 12px;");
            }
            
            @Override
            protected void updateItem(Double progress, boolean empty) {
                super.updateItem(progress, empty);
                
                if (empty || progress == null) {
                    setGraphic(null);
                    setText(null);
                    setStyle("-fx-background-color: #222226;");
                } else {
                    progressBar.setProgress(progress);
                    
                    if (progress < 0) {
                        progressBar.setProgress(1.0);
                        percentageLabel.setText("Error!");
                        progressBar.setStyle("-fx-accent: #ffffffff; " +"-fx-background-color: #333333;");
                    } else if (progress == 0) {
                        percentageLabel.setText("0%");
                        progressBar.setStyle("-fx-accent: #ffffffff; " +"-fx-background-color: #333333;");
                    } else if (progress < 0.3) {
                        int percentage = (int) (progress * 100);
                        percentageLabel.setText(percentage + "%");
                        progressBar.setStyle("-fx-accent: #ffffffff; " +"-fx-background-color: #333333;");
                    } else if (progress < 0.7) {
                        int percentage = (int) (progress * 100);
                        percentageLabel.setText(percentage + "%");
                        progressBar.setStyle("-fx-accent: #ffffffff; " +"-fx-background-color: #333333;");
                    } else if (progress < 1.0) {
                        int percentage = (int) (progress * 100);
                        percentageLabel.setText(percentage + "%");
                        progressBar.setStyle("-fx-accent: #ffffffff; " +"-fx-background-color: #333333;");
                    } else {
                        percentageLabel.setText("100%");
                        progressBar.setStyle("-fx-accent: #ffffffff; " +"-fx-background-color: #333333;");
                    }
                    
                    setGraphic(container);
                    setText(null);
                    setStyle("-fx-background-color: #222226;");
                }
            }
        });
        
        table.setRowFactory(tv -> {
            TableRow<AnalysisResult> row = new TableRow<>();
            
            row.itemProperty().addListener((obs, oldItem, newItem) -> {
                if (newItem == null) {
                    row.setVisible(false);
                    row.setManaged(false);
                    row.setStyle("-fx-background-color: transparent; -fx-border-color: transparent;");
                } else {
                    row.setVisible(true);
                    row.setManaged(true);
                    if (row.isSelected()) {
                        row.setStyle("-fx-background-color: #5f6063;");
                    } else if (row.isHover()) {
                        row.setStyle("-fx-background-color: #5f6063;");
                    } else {
                        row.setStyle("-fx-background-color: #222226;");
                    }
                }
            });
            
            row.selectedProperty().addListener((obs, wasSelected, isNowSelected) -> {
                if (row.getItem() != null) {
                    if (isNowSelected) {
                        row.setStyle("-fx-background-color: #5f6063;");
                    } else if (row.isHover()) {
                        row.setStyle("-fx-background-color: #5f6063;");
                    } else {
                        row.setStyle("-fx-background-color: #222226;");
                    }
                }
            });
            
            row.hoverProperty().addListener((obs, wasHovered, isNowHovered) -> {
                if (row.getItem() != null && !row.isSelected()) {
                    if (isNowHovered) {
                        row.setStyle("-fx-background-color: #5f6063;");
                    } else {
                        row.setStyle("-fx-background-color: #222226;");
                    }
                }
            });
            
            return row;
        });
        
        table.getColumns().addAll(nameCol, wordCol, numberCol, uniqueCol, onceCol, topCol, progressCol);
        
        ScrollPane scrollPane = new ScrollPane(table);
        scrollPane.setFitToHeight(true);
        scrollPane.setFitToWidth(true); 
        scrollPane.setStyle(
            "-fx-background-color: #222226;" +
            "-fx-background: #222226;" +
            "-fx-border-color: transparent;" +
            "-fx-padding: 0;"
        );
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        
        VBox container = new VBox(10);
        container.setPadding(new Insets(20));
        container.setStyle("-fx-background-color: #222226;");
        
        // Global progress bar
        globalProgressBar = new ProgressBar(0);
        globalProgressBar.setPrefWidth(Double.MAX_VALUE);
        globalProgressBar.setPrefHeight(20);
        
        globalStatusLabel = new Label("Analyzing files...");
        globalStatusLabel.setStyle("-fx-text-fill: white; -fx-font-size: 14px;");
        
        VBox.setVgrow(scrollPane, Priority.ALWAYS);
        VBox.setVgrow(globalProgressBar, Priority.NEVER);
        VBox.setVgrow(globalStatusLabel, Priority.NEVER);
        
        scrollPane.setMaxWidth(Double.MAX_VALUE);
        scrollPane.setMaxHeight(Double.MAX_VALUE);
        globalProgressBar.setMaxWidth(Double.MAX_VALUE);
        
        container.getChildren().addAll(scrollPane, globalProgressBar, globalStatusLabel);
        contentArea.getChildren().add(container);
        
        VBox.setVgrow(container, Priority.ALWAYS);
        
        contentArea.widthProperty().addListener((obs, oldVal, newVal) -> {
            adjustTableColumns(newVal.doubleValue() - 40); 
        });
        
        adjustTableColumns(contentArea.getWidth() - 40);
        
        table.refresh();
    }
    
    private void adjustTableColumns(double availableWidth) {
        if (table == null || table.getColumns().isEmpty() || availableWidth <= 0) {
            return;
        }
        
        double totalPrefWidth = 0;
        double[] columnWeights = {1.0, 0.8, 0.9, 0.7, 1.8, 1.8, 1.5}; // أوزان نسبية للأعمدة
        
        for (double weight : columnWeights) {
            totalPrefWidth += weight;
        }
        
        double columnWidthMultiplier = availableWidth / totalPrefWidth;
        
        for (int i = 0; i < table.getColumns().size() && i < columnWeights.length; i++) {
            TableColumn<?, ?> column = table.getColumns().get(i);
            double newWidth = columnWeights[i] * columnWidthMultiplier;
            column.setPrefWidth(Math.max(80, newWidth)); 
        }
    }
    
    private void showWelcomeScreen() {
        contentArea.getChildren().clear();
        
        VBox welcomeBox = new VBox(20);
        welcomeBox.setPadding(new Insets(40));
        welcomeBox.setStyle("-fx-background-color: #222226;");
        welcomeBox.setAlignment(Pos.CENTER);
        
        Label welcomeTitle = new Label("Welcome to File Analysis Tool");
        welcomeTitle.setStyle("-fx-text-fill: white; -fx-font-size: 20px; -fx-font-weight: bold;");
        
        Label welcomeSubtitle = new Label("Add files using the sidebar and click 'Analyze Files' to start analysis.");
        welcomeSubtitle.setStyle("-fx-text-fill: white; -fx-font-size: 14px;");
        welcomeSubtitle.setWrapText(true);
        welcomeSubtitle.setMaxWidth(500);
        
        welcomeBox.getChildren().addAll(welcomeTitle, welcomeSubtitle);
        contentArea.getChildren().add(welcomeBox);
    }
   
    private String getFileExtension(File file) {
        String name = file.getName();
        int lastIndexOf = name.lastIndexOf(".");
        if (lastIndexOf == -1) {
            return "Unknown";
        }
        return name.substring(lastIndexOf + 1).toUpperCase();
    }

    private void updateFileList() {
        fileListView.getItems().clear();
        for (File file : selectedFiles) {
            fileListView.getItems().add(file.getName() + " (" + file.length() + " bytes, type " + getFileExtension(file) + ")");
        }
        
        analyzeBtn.setDisable(selectedFiles.isEmpty());
        deleteFilesBtn.setDisable(selectedFiles.isEmpty());
        clearAllBtn.setDisable(selectedFiles.isEmpty());
        
        if (selectedFiles.isEmpty()) {
            analysisResults.clear();
            showWelcomeScreen();
        }
        
        if (table != null) {
            table.refresh();
        }
    }

    private Stage getStage() {
        return (Stage) fileListView.getScene().getWindow();
    }
}