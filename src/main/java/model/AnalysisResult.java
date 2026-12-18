package model;

public class AnalysisResult {
    private String fileName;
    private int wordCount;
    private int uniqueWords;
    private String topFreqWords;
    private int numberCount;
    private String onceOccurringWords;
    private double progress;

    public AnalysisResult(String fileName, int wordCount, int uniqueWords, 
                         String topFreqWords, int numberCount, String onceOccurringWords) {
        this(fileName, wordCount, uniqueWords, topFreqWords, numberCount, onceOccurringWords, 0.0);
    }
    
    public AnalysisResult(String fileName, int wordCount, int uniqueWords, 
                         String topFreqWords, int numberCount, String onceOccurringWords, double progress) {
        this.fileName = fileName;
        this.wordCount = wordCount;
        this.uniqueWords = uniqueWords;
        this.topFreqWords = topFreqWords;
        this.numberCount = numberCount;
        this.onceOccurringWords = onceOccurringWords;
        this.progress = progress;
    }

    // Getters and setters
    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public int getWordCount() {
        return wordCount;
    }

    public void setWordCount(int wordCount) {
        this.wordCount = wordCount;
    }

    public int getUniqueWords() {
        return uniqueWords;
    }

    public void setUniqueWords(int uniqueWords) {
        this.uniqueWords = uniqueWords;
    }

    public String getTopFreqWords() {
        return topFreqWords;
    }

    public void setTopFreqWords(String topFreqWords) {
        this.topFreqWords = topFreqWords;
    }

    public int getNumberCount() {
        return numberCount;
    }

    public void setNumberCount(int numberCount) {
        this.numberCount = numberCount;
    }

    public String getOnceOccurringWords() {
        return onceOccurringWords;
    }

    public void setOnceOccurringWords(String onceOccurringWords) {
        this.onceOccurringWords = onceOccurringWords;
    }
    
    public double getProgress() {
        return progress;
    }
    
    public void setProgress(double progress) {
        this.progress = progress;
    }
}