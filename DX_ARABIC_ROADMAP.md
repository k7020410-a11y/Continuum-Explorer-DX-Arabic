# Continuum Explorer DX Arabic

هذا المستودع Fork مستقل من [troikoss/Continuum-Explorer](https://github.com/troikoss/Continuum-Explorer).

## حالة المرحلة الأولى

- المستودع: `k7020410-a11y/Continuum-Explorer-DX-Arabic`
- المصدر upstream: `troikoss/Continuum-Explorer`
- فرع التطوير: `development`
- نقطة الرجوع: `checkpoint-before-dx-arabic`
- البناء والاختبارات: GitHub Actions فقط عبر `.github/workflows/android-ci.yml`

## نتائج الفحص الساكن

- التطبيق مبني باستخدام Kotlin وJetpack Compose، مع وحدة Android واحدة باسم `app`.
- يدعم المشروع مزوّدي تخزين محليين وSAF ومزوّدي الشبكة، لذلك يجب أن تبقى التغييرات واعية بمصدر الملف بدل افتراض وجود مسار محلي فقط.
- واجهة عرض الملفات موجودة في `ui/FileContent.kt` و`ui/FileView.kt`، وتستخدم `LazyVerticalGrid` مع مفاتيح مستقرة للملفات والمجموعات.
- جلب الملفات وإعادة تحميل المجلدات يمر عبر `FileExplorerState` و`UniversalFileFetcher` ومزوّدي التخزين.
- عمليات الأرشيف وعمليات الملفات الثقيلة تستخدم `Dispatchers.IO` في أجزاء أساسية، وسيتم قياس أي تعديل أداء بدل استنتاج التحسن من الكود فقط.
- عارض الصور والفيديو والأرشيف موجودون كأنشطة منفصلة في النسخة الأصلية، مع الحفاظ على سلوك الامتدادات الحالية في المراحل التالية.
- موارد اللغات الحالية تشمل الإنجليزية والفرنسية والتركية والإسبانية والبرتغالية؛ إضافة العربية الكاملة ستتم مع مراجعة جميع مفاتيح `strings.xml` ودعم RTL، لا بإضافة ترجمة جزئية أو أزرار وهمية.

## سياسة التنفيذ

كل مرحلة مستقلة في Commit منفصل. لا يتم تشغيل Gradle أو Android SDK محليًا في بيئة التطوير؛ التحقق والبناء وإخراج APK يتم من GitHub Actions فقط. لا يعتبر أي APK نهائيًا قبل نجاح اختبارات GitHub وتحقق الوظائف المطلوبة.
