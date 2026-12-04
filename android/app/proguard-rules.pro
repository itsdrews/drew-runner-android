# Rotas de navegação tipadas são serializadas pelo kotlinx.serialization.
-keepclassmembers @kotlinx.serialization.Serializable class com.drew.speed.navigation.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
