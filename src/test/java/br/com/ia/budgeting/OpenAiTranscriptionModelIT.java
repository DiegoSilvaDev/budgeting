package br.com.ia.budgeting;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.audio.transcription.AudioTranscriptionPrompt;
import org.springframework.ai.openai.OpenAiAudioTranscriptionModel;
import org.springframework.ai.openai.OpenAiAudioTranscriptionOptions;
import org.springframework.ai.openai.api.OpenAiAudioApi;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "OPENAI_API_KEY", matches = ".+")
public class OpenAiTranscriptionModelIT {
    @Autowired
    OpenAiAudioTranscriptionModel openAiAudioTranscriptionModel;

    @ParameterizedTest
    @CsvSource({
            "1.ogg, 34 reais",
            "2.ogg, 85 reais",
            "3.ogg, 240 reais",
            "4.ogg, 60 reais",
            "5.ogg, 90 reais"
    })
    public void should_containExpectedKeyword_when_audioFilesAreProcessed(String fileName, String expectedKeyword) {
        var recording = new ClassPathResource("audio/"  + fileName);

//        var options = OpenAiAudioTranscriptionOptions.builder()
//                .model("whisper-1")
//                .language("pt")
//                .temperature(0f)
//                .responseFormat(OpenAiAudioApi.TranscriptResponseFormat.TEXT)
//                .prompt(prompt)
//                .build();
//        var transcriptionPrompt = new AudioTranscriptionPrompt(recording, options);

        var response = openAiAudioTranscriptionModel.call(recording);

//        assertThat(response).isNotNull();
        assertThat(response).contains(expectedKeyword);
        System.out.println(response);

    }
}
