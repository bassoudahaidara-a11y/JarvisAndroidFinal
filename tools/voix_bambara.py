"""Fabrique les voix des contes avec facebook/mms-tts-bam (licence CC-BY-NC : usage non commercial)."""
import hashlib, os, re
import scipy.io.wavfile, torch
from transformers import AutoTokenizer, VitsModel

source = open("app/src/main/java/com/bassouda/jarvis/BambaraStories.kt", encoding="utf-8").read()
lines = [t for t in re.findall(r'^\s+"([^"\n]{25,})"[,)]', source, re.M)]
model = VitsModel.from_pretrained("facebook/mms-tts-bam")
tokenizer = AutoTokenizer.from_pretrained("facebook/mms-tts-bam")
model.speaking_rate = 0.85
os.makedirs("app/src/main/assets/bam", exist_ok=True)
for text in lines:
    torch.manual_seed(1)
    with torch.no_grad():
        wave = model(**tokenizer(text, return_tensors="pt")).waveform[0].numpy()
    name = hashlib.md5(text.encode()).hexdigest()
    scipy.io.wavfile.write(f"app/src/main/assets/bam/{name}.wav", model.config.sampling_rate, (wave * 32767).clip(-32768, 32767).astype("int16"))
print(len(lines), "phrases")
