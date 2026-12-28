# StoryVerse AI — المرحلة الثالثة (Phase 3) — الإصدار 0.3.0

تطبيق أندرويد أصلي (Kotlin + Jetpack Compose + Material 3 + Room) لكتابة القصص والسكريبتات وتوليد الصور والأصوات والفيديوهات القصيرة بالـ AI — كل حاجة على المجاني.

## الجديد في المرحلة الثالثة

### 1. أصوات AI حقيقية (OpenAI-compatible TTS)
- نوع مزود جديد في الإعدادات: «صوت». لكل بروفايل: Base URL، مفتاح API (مشفّر AES-256-GCM بمفتاح Android Keystore على الجهاز)، الموديل، واسم الصوت. الطلب `POST {baseUrl}/audio/speech` بالـ JSON `{model, input, voice, response_format:"wav"}` مع `Authorization: Bearer <key>`، والرد (WAV) بيتحفظ على الجهاز.
- تعبئة سريعة: **Groq** (مجاني) `https://api.groq.com/openai/v1` — `canopylabs/orpheus-v1-english` (autumn, diana, hannah, austin, daniel, troy) و`canopylabs/orpheus-arabic-saudi` (abdullah, fahad, sultan, lulwa, noura, aisha). حد Groq 200 حرف للطلب، فالتطبيق بيقسّم النص عند نهايات الجمل ويلزق مقاطع الـ WAV في ملف واحد. **Pollinations** `https://gen.pollinations.ai/v1` بمفتاح `sk_` وموديل `openai/tts-1`. **OpenAI TTS** بمفتاحك (مدفوع، مش الافتراضي).
- مصدر الصوت: «صوت AI (المزود النشط)» افتراضي، أو «صوت الجهاز - روبوتي» (Android TextToSpeech القديم، بديل واضح بس).
- اختبار الصوت بنص تجربة جاهز وزرار «اختبار مزود الصوت النشط» وتشغيل للصوت التجريبي.
- مفيش مفاتيح ثابتة في الكود، والأخطاء بتظهر بالنص.

### 2. تطوير الاستوديو الصوتي
- حوار المشهد بيتحول صوت AI في `filesDir/audio/<projectId>/scene_<n>.wav` مع زرار تشغيل/إيقاف في كارت المشهد.
- **صوت لكل شخصية**: خانة «صوت الشخصية (اختياري)». لو الحوار سطور «الاسم: الكلام» والأسماء مطابقة للشخصيات، كل سطر بيتولد بصوت شخصيته والمقاطع بتتلزق في ملف واحد.
- «توليد صوت لكل الحوار» في تبويب المشاهد بتقدّم ظاهر.
- الاستوديو في المكتبة بيوضح مصدر الصوت الحالي.

### 3. مونتاج فيديو محلي (مجاني، أوفلاين)
- تبويب «فيديو» فيه تايم لاين بكل مشهد (صورة أو كارت بلون، مدة الصوت أو 4 ثواني، فيه صوت ولا لأ).
- «تصدير فيديو MP4»: 1280×720، 24 فريم/ثانية، H.264 + AAC بـ MediaCodec/MediaMuxer مباشرة (من غير أي اعتمادية جديدة): صورة كل مشهد أو كارت لون بعنوان المشهد لمدة صوته، أو 4 ثواني من غير صوت، مع السكة الصوتية. الناتج `filesDir/videos/<projectId>/<title>.mp4`.
- نفس التصدير بيكتب ملف SRT بنفس الاسم من حوارات المشاهد.
- تقدّم حقيقي وأخطاء صريحة، وزرار «معاينة» جوه التطبيق، والفيديوهات بتظهر في المكتبة.
- **بدون توليد فيديو بالـ AI**: text-to-video مش مربوط لأن المزودات المجانية مش متاحة من غير رصيد مدفوع. مفيش زرار وهمي، والملاحظة موجودة في «عن التطبيق».

## من المرحلتين الأولى والتانية (لسه شغال)
المشاريع، الشخصيات، ذاكرة القصة، المشاهد، كاتب السكريبت، توليد المشاهد، توليد الصور (Pollinations المجاني أو مزود صور متوافق مع OpenAI)، المخرج التلقائي، المكتبة، واجهة عربية RTL وإنجليزي اختياري.

## مجاني بالكامل
مفيش اعتمادية مدفوعة ولا اشتراك ولا مفاتيح ثابتة. Pollinations للصور بدون مفتاح، Groq بطبقة مجانية للنصوص والصوت، Gemini free tier وOpenRouter free وOllama متاحين كتعبئة سريعة. الفيديو بيتعمل على الجهاز. GitHub Actions بيبني الـ APK.

## تحميل الـ APK
1. تبويب **Actions** ← آخر تشغيل ناجح لـ "Android Debug Build" ← **Artifacts** ← `storyverse-debug-apk`.
2. أو من الـ release: https://github.com/ilariajunkook-cyber/storyverse-ai/releases/download/latest-debug/app-debug.apk

**التثبيت**: افتح الملف على الموبايل واسمح بـ "تثبيت تطبيقات من مصادر غير معروفة". ده build debug مش موقّع للمتجر.

## أول تشغيل (المرحلة الثالثة)
1. الإعدادات ← مزودات النصوص ← تعبئة سريعة ← المفتاح ← احفظ ← اختبار.
2. الإعدادات ← مزودات الصوت ← Groq Orpheus (AR/EN) أو Pollinations TTS ← المفتاح ← احفظ ← «اختبار مزود الصوت النشط».
3. اتأكد إن مصدر الصوت على «صوت AI (المزود النشط)».
4. مشروع ← سكريبت ← مشاهد ← صور.
5. تبويب الشخصيات ← صوت الشخصية (اختياري).
6. تبويب المشاهد ← توليد صوت AI أو توليد صوت لكل الحوار ← تشغيل.
7. تبويب فيديو ← تصدير فيديو MP4 ← معاينة (والـ SRT جنبه بنفس الاسم).

## اللي لسه مش موجود (مراحل لاحقة)
الموسيقى والمؤثرات، الـ lip-sync، فحوصات الجودة، مصنع المسلسلات (مواسم وحلقات)، وتوليد الفيديو بالـ AI. مفيش أزرار لأي حاجة منهم.

---

# StoryVerse AI — Phase 3 (English) — version 0.3.0

Native Android app (Kotlin, Jetpack Compose, Material 3, Room) for writing stories and scripts and generating images, voice and short videos with AI — all on free options.

## New in Phase 3

### 1. Real AI voices (OpenAI-compatible TTS)
- New provider kind in Settings: **Voice**. Each voice profile has a Base URL, API key (AES-256-GCM encrypted with an Android Keystore key on device), model and voice name. It calls `POST {baseUrl}/audio/speech` with JSON `{model, input, voice, response_format:"wav"}` and `Authorization: Bearer <key>`, and saves the WAV response on device.
- Free quick-fill presets: **Groq** (free tier) `https://api.groq.com/openai/v1` — `canopylabs/orpheus-v1-english` (autumn, diana, hannah, austin, daniel, troy) and `canopylabs/orpheus-arabic-saudi` (abdullah, fahad, sultan, lulwa, noura, aisha). Groq limits a request to 200 characters, so the app splits text at sentence boundaries and joins the WAV parts into one file. **Pollinations** `https://gen.pollinations.ai/v1` with an `sk_` key and model `openai/tts-1`. **OpenAI TTS** with your own key (paid, clearly labelled, not the default).
- Voice source: "AI voice (active provider)" (default) or "Device voice - robotic" (the old Android TextToSpeech, kept only as a clearly-labelled fallback).
- Voice test with sample text, a "Test active voice provider" button and playback.
- No hardcoded keys; errors are shown as they are.

### 2. Voice studio upgrade
- Scene dialogue becomes an AI voice file at `filesDir/audio/<projectId>/scene_<n>.wav` with a Play/Stop button on the scene card.
- **Per-character voice**: a "Character voice (optional)" field. When dialogue is written as "Name: line" lines matching the project's characters, each line is synthesised with its character's voice and the parts are joined into one file.
- "Generate audio for all dialogue" in the Scenes tab with visible progress.
- The Library voice studio shows the current voice source.

### 3. Local video composer (free, offline)
- A **Video** tab with a scene timeline (image or colour card, audio length or 4 seconds, audio present or not).
- "Export MP4 video": 1280×720, 24 fps, H.264 + AAC via MediaCodec/MediaMuxer directly (no new dependency): each scene's image (or a colour card with its title when there is no image) shown for its audio length, or 4 seconds without audio, with the scenes' audio track. Output: `filesDir/videos/<projectId>/<title>.mp4`.
- The same export writes an SRT subtitle file with the same name from the scene dialogues.
- Real progress and honest errors, an in-app Preview button, and exported videos appear in the Library.
- **No AI video generation**: text-to-video is not wired because free providers are not available without paid credits. No fake button; the About screen says so plainly.

## Still working from Phase 1 and 2
Projects, characters, story memory, scenes, AI scriptwriter, scenes from script, image generation (free Pollinations or an OpenAI-compatible image provider), Auto Director, media library, Arabic RTL UI by default with English optional.

## Free only
No paid dependency or subscription, no hardcoded keys. Pollinations for images needs no key, Groq has a free tier for text and voice, Gemini free tier / OpenRouter free / local Ollama are quick-fill presets. Video composition runs on the device. GitHub Actions builds the APK.

## Download the APK
1. **Actions** tab → latest green "Android Debug Build" → **Artifacts** → `storyverse-debug-apk`.
2. Or the release: https://github.com/ilariajunkook-cyber/storyverse-ai/releases/download/latest-debug/app-debug.apk

**Install**: open the file on the phone and allow "install unknown apps" if asked. This is a debug build, not a store-signed release.

## First run (Phase 3)
1. Settings → text providers → quick-fill → paste key → Save → test.
2. Settings → voice providers → Groq Orpheus (AR/EN) or Pollinations TTS → paste key → Save → "Test active voice provider".
3. Make sure the voice source is "AI voice (active provider)".
4. New project → script → scenes → images.
5. Characters tab → Character voice (optional).
6. Scenes tab → Generate AI voice or Generate audio for all dialogue → Play.
7. Video tab → Export MP4 video → Preview (the SRT is saved next to it with the same name).

## Not here yet (later phases)
Music and sound effects, lip-sync, quality checks, the series factory (seasons and episodes), and AI video generation. No buttons for any of them.
