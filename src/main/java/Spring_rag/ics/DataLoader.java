package Spring_rag.ics;

import jakarta.annotation.PostConstruct;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
public class DataLoader {

    private final VectorStore vectorStore;



    private final JdbcClient jdbcClient;


    @Value("classpath:India_Constitution.pdf")
    private Resource pdfResource;
    public DataLoader(VectorStore vectorStore, JdbcClient jdbcClient) {
        this.vectorStore = vectorStore;
        this.jdbcClient = jdbcClient;
    }


    @PostConstruct
    public void init(){
        Integer count = jdbcClient.sql("select count(*) from vector_store").query(Integer.class).single();
        System.out.println(" No of records in the pg vector store is :: "+ count);
        if(count == 0){
            System.out.println("Loading ICS in pg vectore store ");
            PdfDocumentReaderConfig config = PdfDocumentReaderConfig.builder()
                    .withPagesPerDocument(1)
                    .build();

            PagePdfDocumentReader pagePdfDocumentReader = new PagePdfDocumentReader(pdfResource, config);

            TokenTextSplitter textSplitter = TokenTextSplitter.builder().withChunkSize(300).build();

            vectorStore.accept(textSplitter.apply(pagePdfDocumentReader.get()));

            System.out.println("Application is ready to serve the requests ::  ");

        }
    }
}
