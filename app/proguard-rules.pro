# Project specific ProGuard rules.

# LiteRT-LM: 네이티브 코드(JNI)가 설정·메시지 클래스의 메서드를 이름으로 찾아 부른다.
# 라이브러리에 축소 규칙이 없어서, 지워지거나 이름이 바뀌면 대화를 만들 때 앱이 강제 종료된다.
-keep class com.google.ai.edge.litertlm.** { *; }
