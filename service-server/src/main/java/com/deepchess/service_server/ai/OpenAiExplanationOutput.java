package com.deepchess.service_server.ai;

import java.util.List;

public class OpenAiExplanationOutput {

    public String summary;
    public List<String> whyBest;
    public String mainLine;
    public List<String> concepts;
    public OpenAiExplanationDifficulty difficulty;
}
