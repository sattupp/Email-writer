package com.email.writer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.orm.jpa.EntityManagerFactoryDependsOnPostProcessor;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

@Service
public class EmailGeneratorService {

    private final WebClient webClient;
    private final String apiKey;

    public EmailGeneratorService(WebClient.Builder webClientBuilder, //webClientBuilder ka object bnaya hai jo ki import kra maven se
                                 @Value("${gemini.api.url}") String baseUrl,
                                 @Value("${gemini.api.key}") String geminiApiKey) {
        this.apiKey = geminiApiKey;
        this.webClient = webClientBuilder.baseUrl(baseUrl).build(); //ye baseUrl hogi google ke server ki

//        webClientBuilder ke through webclient ko initialize kr rhe hai and baseUrl bhi set kr rhe hai and uspe hi query(request) bhejenge
    }

    public String generateEmailReply(EmailRequest emailRequest) {
        //Build Prompt
        String prompt = buildPrompt(emailRequest); //ye ek method bnaya "buildPrompt" jha pr emailrequest ki object pass krunga
        //prepare raw json body kyuki gemini ke API se jo structure aya wo match kr jae
        String requestBody = String.format("""
                {
                    "contents": [
                      {
                        "parts": [
                          {
                            "text": "%s"
                          }
                        ]
                      }
                    ]
                  }""", prompt);//prompt jo aya tha usko is format me modify krdiya bcz Gemini ki raw body yhi return kr rhi thi
//        return requestBody;


        //Send request(Google ke server pr request bhejni hai jiske through wo response dega jisko humne response me store kra hai)
        String response = webClient.post()
                .uri(uriBuilder -> uriBuilder
                        .path("/v1beta/models/gemini-2.5-flash:generateContent")
                        .build())
                .header("X-goog-api-key",apiKey)
                .header("Content-Type","application/json")
                .bodyValue(requestBody)
                .retrieve()
                .bodyToMono(String.class)//output ko string me le rha hai
                .block();
//        so basically puri request ye trigger kra and uska complete reqponse ek variable(response) me le rhe ho


//        Extract Response
      return  extractResponseContent(response);
    }

//   response JSON format me aa rha hai but humein to sirf text response se mtlb hai to ab object mapper ka use krke ek object bnaya hai then uska use krke JSON nodes ko read krliya
//    and humein text key chahiye usme se to us text key ko pick kro bcz iske value me hi hmara response hoga email ka

    private String extractResponseContent(String response) {

        try {
            ObjectMapper mapper = new ObjectMapper();
            JsonNode root = mapper.readTree(response); //response ko ek Node me convert krdiya jiska naam root hai
          return root.path("candidates")
                    .get(0) //response me jo candidates hai wo ek array hai jiske andar json hai toh 0th index ke data ko lena hai from array then json ko bhi get ke help se pick kra then inside it there is array so basically "text" tak traverse krke jana hai
                    .path("content")
                    .path("parts")
                    .get(0)
                    .path("text") //path is used for JSON traverse and get(0) while tackling array
                    .asText();
          //isko kehte hai JSON navigation yha pe we are getting a complete JSON jisme se sirf text ka value pick krna tha to aise kra
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

//    private String buildPrompt(EmailRequest emailRequest) {
//        //string ko modify nhi krskte thats why used Stringbuilder
//        StringBuilder prompt = new StringBuilder();
//        prompt.append("Generate a Professional email reply for the following email:");
//        if (emailRequest.getTone() != null && !emailRequest.getTone().isEmpty()) {
//            prompt.append("Use a ").append(emailRequest.getTone()).append("tone.");  //eg->Use a casual tone.
//        }
//
//
//
//        prompt.append("Original Email: \n").append(emailRequest.getEmailContent());
//        return prompt.toString(); //ye jo complete prompt hai usme
//        //Generat a Professional email reply for the following email: Use a {tone_name} tone. Original email:
//        //email ka content ye sab return hoke jaega and store hoga prompt variable me jo ki call kr rha tha "buildPrompt"
//    }

    private String buildPrompt(EmailRequest emailRequest) {
        StringBuilder prompt = new StringBuilder();

        prompt.append("You are an AI email assistant for a business context. ")
                .append("Always generate a professional, polite, and context-appropriate email reply. ")
                .append("Do not mention that you are an AI or give meta explanations. ")
                .append("If the incoming email is irrelevant, inappropriate, or personal, respond with a polite professional decline. ");

        if (emailRequest.getTone() != null && !emailRequest.getTone().isEmpty()) {
            prompt.append("Use a ").append(emailRequest.getTone())
                    .append(" tone for the reply. ");
        }

        prompt.append("Keep the reply concise, natural, and human-like. ")
                .append("Do not repeat the original text, only write the reply.\n\n")
                .append("Original Email:\n")
                .append(emailRequest.getEmailContent());

        return prompt.toString();
    }




    //Send Request


    //Extract response qki humein json me milega par humein sirf text dena hai
}

