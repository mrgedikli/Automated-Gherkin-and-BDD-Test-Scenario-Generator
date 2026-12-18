package edu.gtu.cse443.gherkingen.gui;

/** What the user entered in the LLM settings: the address of the service and the model name. */
record LlmChoice(String endpoint, String model) {}
