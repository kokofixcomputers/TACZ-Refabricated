package com.tacz.guns.command.sub;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.Dynamic2CommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.arguments.SerializableArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.concurrent.CompletableFuture;

/** The {@code /tacz config} key. 26.4 only accepts its own serializable argument types in the command tree. */
public final class ConfigKeyArgument implements SerializableArgument.ContextFree<ConfigCommand.ConfigKey> {
    private static final ConfigKeyArgument INSTANCE = new ConfigKeyArgument();
    public static final SerializableArgument.Type<ConfigKeyArgument> TYPE = SerializableArgument.singletonType(INSTANCE);
    private static final Dynamic2CommandExceptionType INVALID = new Dynamic2CommandExceptionType(
            (found, constants) -> Component.translatable("commands.tacz.arguments.enum.invalid", constants, found));

    private ConfigKeyArgument() {
    }

    public static com.mojang.brigadier.arguments.ArgumentType<ConfigCommand.ConfigKey> configKey() {
        return INSTANCE.toBrigadier();
    }

    @Override
    public SerializableArgument.Type<ConfigKeyArgument> type() {
        return TYPE;
    }

    @Override
    public ConfigCommand.ConfigKey parse(StringReader reader) throws CommandSyntaxException {
        String name = reader.readUnquotedString();
        try {
            return ConfigCommand.ConfigKey.valueOf(name);
        } catch (IllegalArgumentException e) {
            throw INVALID.createWithContext(reader, name, Arrays.toString(ConfigCommand.ConfigKey.values()));
        }
    }

    @Override
    public CompletableFuture<Suggestions> listSuggestions(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder) {
        return SuggestionContext.suggest(Arrays.stream(ConfigCommand.ConfigKey.values()).map(Enum::name), builder);
    }
}
