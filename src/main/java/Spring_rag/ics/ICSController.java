package Spring_rag.ics;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
public class ICSController {

    private final VectorStore vectorStore;
    private final ChatModel chatModel;


    public ICSController(VectorStore vectorStore, ChatModel chatModel) {
        this.vectorStore = vectorStore;
        this.chatModel = chatModel;
    }

    private String prompt = "Your Task is to provide the answer to the questions about Indian Constitution" +
            "Section to provide accurate answers. If you are not sure you simply say i dont know the answer" +
            "Question:{input}" +
            "" +
            "Documents : {documents}";

    @GetMapping("/")
    public String simplify(@RequestParam(value = "question", defaultValue = "List all the articles from Indian Constitution") String question){
        PromptTemplate promptTemplate = new PromptTemplate(prompt);
        Map<String, Object> promptParameters = new HashMap<>();
        promptParameters.put("input", question);
        promptParameters.put("documents", findSimilarityData(question));

        return chatModel.call(promptTemplate.create(promptParameters)).getResult().getOutput().getText();
    }

    private String findSimilarityData(String question) {
        List<Document> documents = vectorStore.similaritySearch(SearchRequest.builder().query(question).topK(5).build());


        return documents.stream().map(doc -> doc.toString()).collect(Collectors.joining());

    }
}
