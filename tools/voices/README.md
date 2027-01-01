# The voices that come with the app

Coach, Surfer dude, Surfer dudette, Girlfriend and Brutal honesty 18+ are sound files in `app/src/main/assets/voice`. They are made by AI, by
[Qwen3-TTS](https://github.com/QwenLM/Qwen3-TTS) (Apache 2.0), from a description in words. No real person was copied.

`reference/` has the sample that gives each voice its sound, and `reference.json` what is said in it.

After changing what one of them says:

1. Run the unit tests. They write the list of lines to `app/build/voices`, and `RecordingsTest` tells what is missing.
2. Set up Python 3.10 or newer with an NVIDIA card (about 8 GB of memory), ffmpeg, and `pip install torch torchaudio qwen-tts`.
   The models are about 6 GB and are downloaded the first time.
3. Run `python tools/voices/record.py WORKDIR`. It records only what is missing and removes what is no longer said. Every sound is
   checked by speech recognition (Whisper) and recorded again when the words are wrong.
4. Run the unit tests again.
