package service;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.IOException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;

import model.AnalysisResult;

public class TextAnalyzerService {
    
    public AnalysisResult analyzeFile(File file) {
        try {
            String filename = file.getName();

            String content ;
            String lowerName = filename.toLowerCase();
            if (lowerName.endsWith(".pdf")) {
                content = readPdfContent(file);
            } else if (lowerName.endsWith(".docx")) {
                content = readDocxContent(file);
            } else if (lowerName.endsWith(".txt")) {
                content = readFileContent(file);
            } else {
                return new AnalysisResult(
                    filename, 0, 0, "Unsupported file format", 0, "", -1.0
                );
            }
            
            String[] words = splitIntoWords(content);
            
            int wordCount = words.length;
            
            int numberCount = countNumbers(content);
            
            int uniqueWordsCount = calculateUniqueWordsCount(words);
            
            String onceOccurringWords = findOnceOccurringWords(words);
            
            String topFrequentWords = findTopFrequentWords(words, 3);
            
            return new AnalysisResult(
                filename,
                wordCount, 
                uniqueWordsCount,
                topFrequentWords,
                numberCount,
                onceOccurringWords
            );
            
        } catch (IOException e) {
            return new AnalysisResult("Error", 0, 0, "Error: " + e.getMessage(), 0, "", -1.0);
        }
    }
    
    private String readFileContent(File file) throws IOException {
        StringBuilder content = new StringBuilder();
        
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line).append(" ");
            }
        }
        
        return content.toString();
    }

    private String readPdfContent(File file) throws IOException {
        StringBuilder content = new StringBuilder();
    
        try (PDDocument document = PDDocument.load(file)) {  // Try loading File directly
            if (!document.isEncrypted()) {
                PDFTextStripper stripper = new PDFTextStripper();
                stripper.setSortByPosition(true);
                stripper.setLineSeparator("\n");  // Fixed typo: was "linesoperator"
                
                String text = stripper.getText(document);
                content.append(text);
            } else {
                throw new IOException("Encrypted PDF files are not supported");
            }
        }
        
        return content.toString();
    }

    private String readDocxContent(File file) throws IOException {
        StringBuilder content = new StringBuilder();
        
        try (FileInputStream fis = new FileInputStream(file);
             XWPFDocument document = new XWPFDocument(fis);
             XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
            
            String text = extractor.getText();
            if (text == null || text.trim().isEmpty()) {
                throw new IOException("DOCX file appears to be empty or corrupted");
            }
            content.append(text);
        } catch (Exception e) {
            throw new IOException("Failed to read DOCX file: " + e.getMessage(), e);
        }
        
        return content.toString();
    }
    
    private String[] splitIntoWords(String content) {
        if (content == null || content.trim().isEmpty()) {
            return new String[0];
        }
        return content.split("[^a-zA-Z0-9']+");
    }
    
    private int countNumbers(String content) {
        if (content == null || content.trim().isEmpty()) {
            return 0;
        }
        
        String numberPattern = "\\b\\d+(\\.\\d+)?\\b";
        Pattern pattern = Pattern.compile(numberPattern);
        Matcher matcher = pattern.matcher(content);
        
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }
    
    private int calculateUniqueWordsCount(String[] words) {
        if (words == null || words.length == 0) {
            return 0;
        }
        
        Set<String> uniqueWordsSet = new HashSet<>();
        
        for (String word : words) {
            if (!word.trim().isEmpty()) {
                String cleanWord = word.toLowerCase().trim();
                uniqueWordsSet.add(cleanWord);
            }
        }
        
        return uniqueWordsSet.size();
    }

    private String findOnceOccurringWords(String[] words) {
        if (words == null || words.length == 0) {
            return "None";
        }
        
        Map<String, Integer> wordFrequency = new HashMap<>();
        
        for (String word : words) {
            if (!word.trim().isEmpty()) {
                String cleanWord = word.toLowerCase().trim();
                wordFrequency.put(cleanWord, wordFrequency.getOrDefault(cleanWord, 0) + 1);
            }
        }
        
        // Filter words that appear only once
        List<String> onceWords = wordFrequency.entrySet()
                .stream()
                .filter(entry -> entry.getValue() == 1)
                .map(Map.Entry::getKey)
                .sorted()
                .limit(5)
                .collect(Collectors.toList());
        
        if (onceWords.isEmpty()) {
            return "None";
        }
        
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < onceWords.size(); i++) {
            if (i > 0) {
                result.append(", ");
            }
            result.append(onceWords.get(i));
            
            // Add ellipsis if there are more words
            if (i == 4 && wordFrequency.values().stream().filter(v -> v == 1).count() > 5) {
                result.append(" ...");
                break;
            }
        }
        
        return result.toString();
    }
    
    private String findTopFrequentWords(String[] words, int topN) {
    if (words == null || words.length == 0) {
        return "None";
    }
    
    // List of common stop words to filter out
    Set<String> stopWords = new HashSet<>(Arrays.asList(
        "the", "a", "an", "and", "or", "but", "in", "on", "at", "to", 
        "for", "of", "with", "by", "is", "are", "was", "were", "be", 
        "been", "being", "have", "has", "had", "do", "does", "did", 
        "will", "would", "shall", "should", "may", "might", "must", 
        "can", "could", "i", "you", "he", "she", "it", "we", "they", 
        "me", "him", "her", "us", "them", "my", "your", "his", "its", 
        "our", "their", "this", "that", "these", "those", "am", "as", 
        "from", "not", "so", "too", "very", "just", "then", "than"
    ));
    
    Map<String, Integer> wordFrequency = new HashMap<>();
    
    for (String word : words) {
        if (!word.trim().isEmpty()) {
            String cleanWord = word.toLowerCase().trim();
            // Filter out stop words and very short words (single characters)
            if (!stopWords.contains(cleanWord) && cleanWord.length() > 1) {
                wordFrequency.put(cleanWord, wordFrequency.getOrDefault(cleanWord, 0) + 1);
            }
        }
    }
    
    List<Map.Entry<String, Integer>> sortedWords = wordFrequency.entrySet()
            .stream()
            .sorted((entry1, entry2) -> entry2.getValue().compareTo(entry1.getValue()))
            .limit(topN)
            .collect(Collectors.toList());
    
    if (sortedWords.isEmpty()) {
        return "None";
    }
    
    StringBuilder result = new StringBuilder();
    for (int i = 0; i < sortedWords.size(); i++) {
        Map.Entry<String, Integer> entry = sortedWords.get(i);
        if (i > 0) {
            result.append(", ");
        }
        result.append(entry.getKey()).append(" (").append(entry.getValue()).append(")");
    }
    
    return result.toString();
}
}