# StoryVerse AI — المرحلة التانية (Phase 2)

تطبيق أندرويد أصلي (Kotlin + Jetpack Compose + Material 3 + Room) لكتابة القصص والسكريبتات وتوليد الصور والأصوات بالـ AI.

## الجديد في المرحلة التانية

- **أكتر من مزود**: بروفايلات مزودين في Room (اسم، Base URL، موديل، مفتاح API مشفّر AES-256-GCM بمفتاح Android Keystore على الجهاز، نوع: نصوص أو صور، هل هو النشط). تضيف/تعدل/تحذف بروفايل، وتختار مزود النصوص النشط ومزود الصور النشط. التعبئة السريعة موجودة (Gemini free، Groq free، OpenRouter free، Ollama المحلي).
- **توليد صور حقيقي ومجاني**: افتراضياً Pollinations (`image.pollinations.ai`) بدون أي مفتاح، والصور بتتحفظ في `filesDir/images/<projectId>/scene_<n>.png`. لو ضفت مزود صور متوافق مع OpenAI بمفتاح، تقدر تختاره كمصدر للصور من الإعدادات (endpoint `/images/generations`). لكل مشهد زرار «توليد صورة» بيستخدم الوصف البصري أو وصف المشهد + أسلوب المشروع، والصورة بتظهر في التطبيق وفي المكتبة. الأخطاء بتظهر بصراحة (شبكة، HTTP، رد غير متوقع).
- **توليد المشاهد من السكريبت**: زرار في تبويب المشاهد يطلب من مزود النصوص النشط تقسيم السكريبت لـ JSON فيه قائمة مشاهد (عنوان، وصف، وصف بصري، حوار) وبيحفظها كمشاهد. لو الرد مش JSON صالح بتظهر رسالة واضحة من غير ما يحفظ حاجة.
- **استوديو صوتي على الجهاز**: Android TextToSpeech (`synthesizeToFile`) بيحفظ WAV لحوار مشهد أو لأي نص تكتبه، مع اختيار عربي / إنجليزي. الحوار بيتحفظ في `filesDir/audio/<projectId>/scene_<n>.wav` والنص الحر في `audio/studio/`. لو بيانات صوت عربي مش متسطبة على الجهاز بتظهر رسالة واضحة بتقول كده (مفيش صوت وهمي).
- **المكتبة**: شاشة من التبويب السفلي فيها الاستوديو الصوتي وقايمة الصور والأصوات متجمعة حسب المشروع، مع معاينة صور (Coil) وتشغيل صوت (MediaPlayer) وحذف.
- **المخرج التلقائي**: زرار في أعلى المشروع بيشغّل السلسلة: سكريبت (لو فاضي) ← مشاهد (لو فاضية) ← صورة لكل مشهد ← صوت للمشاهد اللي فيها حوار (لو الـ TTS متاح). بيظهر حالة لكل خطوة (في الانتظار / شغال / تم / اتخطى / خطأ) وبوقف برسالة خطأ صريحة لو فشلت خطوة. مش بيعرض تقدّم وهمي.
- **الإعدادات**: لغة التطبيق والمظهر زي الأول. ملاحظة في الإعدادات وعن التطبيق إن مونتاج الفيديو والموسيقى والـ lip-sync وفحوصات الجودة لسه جايين في مرحلة لاحقة، ومن غير أزرار ليهم.

## اللي كان شغال من المرحلة الأولى (لسه شغال)

- **المشاريع**: إنشاء وحذف، أنواع (فيلم، مسلسل، أنمي، مانهوا، إعلان، وثائقي، فيديو قصير)، لغة السكريبت (فصحى / مصري / إنجليزي)، أسلوب، وفكرة.
- **كاتب سكريبت بالـ AI**: طلب حقيقي لمزود النصوص النشط (OpenAI Chat Completions) والناتج بيتحفظ في المشروع.
- **الشخصيات** و**ذاكرة القصة** (حقيقة / قاعدة / حدث / عالم) و**المشاهد** (إضافة / تعديل / حذف مع حالة).
- واجهة عربية RTL افتراضياً مع إنجليزي اختياري، وكل زرار بيشتغل فعلاً.

## مجاني بالكامل

- مفيش أي اعتمادية أو خدمة مدفوعة جوه التطبيق، ولا اشتراك، ولا مفاتيح ثابتة في الكود. Pollinations للصور بدون مفتاح، والـ TTS على الجهاز بدون إنترنت.
- GitHub Actions مجاني على الريبوهات العامة وهو اللي بيبني الـ APK.
- مزود النصوص الافتراضي Google Gemini (free tier) عبر الـ OpenAI-compatible endpoint ومحتاج مفتاح مجاني من Google AI Studio. فيه تعبئة سريعة كمان لـ Groq وOpenRouter (موديلات مجانية) وOllama المحلي.

## تحميل الـ APK

1. تبويب **Actions** ← آخر تشغيل ناجح لـ "Android Debug Build" ← **Artifacts** ← `storyverse-debug-apk`.
2. أو من الـ release: https://github.com/ilariajunkook-cyber/storyverse-ai/releases/download/latest-debug/app-debug.apk

**التثبيت**: افتح الملف على الموبايل ولو طلب منك اسمح بـ "تثبيت تطبيقات من مصادر غير معروفة". ده build من نوع debug ومش موقّع للنشر على المتجر.

## أول تشغيل

1. الإعدادات ← التعبئة السريعة (Gemini/Groq/OpenRouter) ← الصق المفتاح المجاني ← احفظ ← "اختبار مزود النصوص النشط".
2. مشروع جديد ← اكتب الفكرة ← تبويب السكريبت ← "اكتب السكريبت بالـ AI" ← تبويب المشاهد ← "توليد المشاهد من السكريبت".
3. لكل مشهد: "توليد صورة" و"توليد صوت" (لو فيه حوار)، أو استخدم "المخرج التلقائي" من أعلى الشاشة.
4. تبويب المكتبة: تلاقي الصور والأصوات، والاستوديو الصوتي لأي نص.

## اللي لسه مش موجود (مراحل لاحقة)

مونتاج الفيديو والتايم لاين، تصدير MP4، الموسيقى والمؤثرات، الـ lip-sync، فحوصات الجودة، مصنع المسلسلات (مواسم وحلقات). مفيش أزرار لأي حاجة منهم.

---

# StoryVerse AI — Phase 2 (English)

Native Android app (Kotlin, Jetpack Compose, Material 3, Room) for writing stories and scripts and generating images and voice with AI.

## New in Phase 2

- **Multiple providers**: Room-backed provider profiles (name, Base URL, model, API key encrypted with AES-256-GCM using an Android Keystore key on device, kind: text or image, active flag). Add/edit/delete profiles and choose the active text provider and active image provider. Quick-fill presets stay (Gemini free, Groq free, OpenRouter free models, local Ollama).
- **Real image generation (free)**: Pollinations (`image.pollinations.ai`) needs no key and downloads a 1024×1024 PNG into `filesDir/images/<projectId>/scene_<n>.png`. If you add an OpenAI-compatible image provider with a key, you can pick it as the image source in Settings (`/images/generations`, supports `b64_json` and `url`). Each scene has a “Generate image” button using its visual prompt or description plus the project style; the image appears in the app and in the Library. Errors are shown honestly (network, HTTP, unexpected response).
- **Scenes from script**: a button in the Scenes tab asks the active text provider to split the saved script into a JSON list of scenes (title, description, visual prompt, dialogue) and saves them as scenes. Invalid JSON shows a clear error and saves nothing.
- **On-device Voice Studio**: Android TextToSpeech (`synthesizeToFile`) saves WAV files for a scene’s dialogue or any typed text, with Arabic/English selection. Scene dialogue goes to `filesDir/audio/<projectId>/scene_<n>.wav` and typed text to `audio/studio/`. If Arabic voice data is missing on the device, a clear message says so (no fake audio).
- **Media Library**: bottom-navigation screen with the Voice Studio card and saved images/audio grouped by project, image thumbnails (Coil), audio playback (MediaPlayer) and delete.
- **Auto Director**: a project action that runs script (if empty) → scenes (if empty) → one image per scene → audio for scenes with dialogue (when TTS is available). It shows per-step status (pending / running / done / skipped / error) and stops with an honest error message on failure. No fake progress.
- **Settings**: app language and theme unchanged, plus a note that video editing, music, lip-sync and quality checks come in a later phase (no buttons for them).

## Free only

- No paid dependency or subscription inside the app, no hardcoded keys. Pollinations needs no key and on-device TTS works offline.
- GitHub Actions is free for public repos and builds the APK.
- Default text provider: Google Gemini (free tier) via its OpenAI-compatible endpoint, needs a free key from Google AI Studio. Presets also cover Groq, OpenRouter free models and local Ollama.

## Download the APK

1. **Actions** tab → latest green “Android Debug Build” → **Artifacts** → `storyverse-debug-apk`.
2. Or the release: https://github.com/ilariajunkook-cyber/storyverse-ai/releases/download/latest-debug/app-debug.apk

**Install**: open the file on the phone and allow “install unknown apps” if asked. This is a debug build, not a store-signed release.

## First run

1. Settings → quick-fill preset (Gemini/Groq/OpenRouter) → paste a free key → Save → “Test active text provider”.
2. New project → premise → Script tab → “Write script with AI” → Scenes tab → “Generate scenes from script”.
3. Per scene: “Generate image” and “Generate audio” (if it has dialogue), or use “Auto Director” from the top bar.
4. Library tab: saved images and audio, plus the Voice Studio for any text.

## Not here yet (later phases)

Video editing and timeline, MP4 export, music and sound effects, lip-sync, quality checks, series factory (seasons and episodes). No buttons for any of them.
