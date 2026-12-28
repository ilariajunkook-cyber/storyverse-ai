# StoryVerse AI — المرحلة الأولى (Phase 1)

تطبيق أندرويد أصلي (Kotlin + Jetpack Compose + Material 3 + Room) لكتابة القصص والسكريبتات بالـ AI.

## اللي بيشتغل فعلاً

- **المشاريع**: إنشاء وحذف، أنواع (فيلم، مسلسل، أنمي، مانهوا، إعلان، وثائقي، فيديو قصير)، لغة السكريبت (فصحى / مصري / إنجليزي)، أسلوب، وفكرة.
- **كاتب سكريبت بالـ AI**: طلب حقيقي لأي مزود متوافق مع OpenAI Chat Completions، والناتج بيتحفظ في المشروع. لو المزود مش متظبط بتظهر رسالة واضحة، ولو حصل خطأ بيتعرض نص الخطأ.
- **الشخصيات**: إضافة / تعديل / حذف.
- **ذاكرة القصة**: ملاحظات (حقيقة / قاعدة / حدث / عالم)، وبتتبعت للـ AI وقت كتابة السكريبت.
- **المشاهد**: إضافة / تعديل / حذف مع حالة (مسودة / جاهز / تم).
- **الإعدادات**: اسم المزود، Base URL، الموديل، مفتاح API (بيتخزن **مشفّر AES-256-GCM** بمفتاح في Android Keystore على الجهاز، ومش بيتبعت لأي مكان غير المزود اللي انت كتبته)، زرار **اختبار الاتصال**، لغة التطبيق (عربي / إنجليزي)، والمظهر (فاتح / غامق / حسب النظام).
- واجهة عربية RTL افتراضياً مع إنجليزي اختياري.
- كل زرار في التطبيق بيشتغل فعلاً — مفيش أزرار وهمية.

## مجاني بالكامل

- مفيش أي اعتمادية أو خدمة مدفوعة جوه التطبيق، ولا اشتراك، ولا تجربة محتاجة فلوس. كل المكتبات مفتوحة المصدر.
- GitHub Actions مجاني على الريبوهات العامة، وهو اللي بيبني الـ APK.
- **المزوّد الافتراضي: Google Gemini (free tier)** عبر واجهته المتوافقة مع OpenAI — بتحتاج مفتاح مجاني من Google AI Studio. وفيه تعبئة سريعة كمان لـ Groq (free tier)، OpenRouter (موديلات مجانية)، وOllama المحلي (بدون مفتاح).
- مفتاحك بيجي منك ومش موجود في الكود.

## تحميل الـ APK

1. تبويب **Actions** → آخر تشغيل لـ "Android Debug Build" → قسم **Artifacts** → `storyverse-debug-apk`.
2. أو من آخر Release: https://github.com/ilariajunkook-cyber/storyverse-ai/releases/download/latest-debug/app-debug.apk

**التثبيت**: افتح الملف على الموبايل، ولو طلبته الإعدادات اسمح بـ "تثبيت تطبيقات من مصادر غير معروفة" للتطبيق اللي فتحته (المتصفح أو الملفات). ده build من نوع debug ومش موقّع للنشر على المتجر.

## أول تشغيل

1. اعمل مفتاح مجاني من Google AI Studio (أو Groq أو OpenRouter).
2. الإعدادات → الصق المفتاح → اضغط "اختبار الاتصال".
3. مشروع جديد → اكتب الفكرة → تبويب السكريبت → "اكتب السكريبت بالـ AI".

## اللي لسه مش موجود (مراحل لاحقة)

توليد الصور، الاستوديو الصوتي، الموسيقى والمؤثرات، محرر الفيديو، مصنع المسلسلات، المدير التلقائي، فحوصات الجودة، وإدارة أكتر من مزود في نفس الوقت. مفيش أزرار لأي حاجة منهم.

---

# StoryVerse AI — Phase 1 (English)

Native Android app (Kotlin, Jetpack Compose, Material 3, Room) for writing stories and scripts with AI.

## What works

- **Projects**: create/delete, types (film, series, anime, manhwa, ad, documentary, short video), script language (Modern Standard Arabic / Egyptian Arabic / English), style, premise.
- **AI scriptwriter**: a real call to any OpenAI-compatible Chat Completions provider; the result is saved into the project. Clear message if no provider is configured, and the provider's error text is shown on failure.
- **Characters**: add / edit / delete.
- **Story memory**: notes (fact / rule / event / world) sent to the AI when writing the script.
- **Scenes**: add / edit / delete with status (draft / ready / done).
- **Settings**: provider name, base URL, model, API key (encrypted with AES-256-GCM using an Android Keystore key, kept on device and only sent to the provider you enter), **Test connection**, app language (Arabic / English), theme (light / dark / system).
- Arabic RTL UI by default with an English option.
- Every button does something real; no fake buttons.

## Free only

- No paid dependency, subscription or paid trial inside the app; all libraries are open source.
- GitHub Actions is free for public repositories and builds the APK.
- **Default provider: Google Gemini (free tier)** through its OpenAI-compatible endpoint (needs a free key from Google AI Studio). Quick-fill presets also cover Groq (free tier), OpenRouter (free models) and local Ollama (no key).
- Your key is yours and is never hardcoded.

## Download the APK

1. **Actions** tab → latest "Android Debug Build" run → **Artifacts** → `storyverse-debug-apk`.
2. Or the latest release: https://github.com/ilariajunkook-cyber/storyverse-ai/releases/download/latest-debug/app-debug.apk

**Install**: open the file on the phone and, if asked, allow "install unknown apps" for the app that opened it. This is a debug build, not a store-signed release.

## First run

1. Get a free key from Google AI Studio (or Groq / OpenRouter).
2. Settings → paste the key → "Test connection".
3. New project → enter the premise → Script tab → "Write script with AI".

## Not in Phase 1

Image generation, voice studio, music and sound, video editor, series factory, auto director, quality checks, multi-provider management. None of them has a button yet.
