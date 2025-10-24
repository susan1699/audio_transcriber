package com.twinmind.audiotranscriber.core


object Constants {
    // 🔥 Use the ASR Model API URL as the Retrofit Base URL
    // We will pass the model path separately.
    const val HF_BASE_URL = "https://api-inference.huggingface.co/"

    // 🔥 Replace with the actual token
    const val HF_TOKEN = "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"

    // Model Endpoints
    const val ASR_ENDPOINT = "models/openai/whisper-large-v3"
    const val SUMMARIZER_ENDPOINT = "models/facebook/bart-large-cnn"
}