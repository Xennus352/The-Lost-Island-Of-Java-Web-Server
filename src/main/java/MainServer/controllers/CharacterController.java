package MainServer.controllers;

import MainServer.models.CharacterClass;
import io.javalin.http.Context;

import java.util.Arrays;
import java.util.List;

public class CharacterController {

    private static final List<CharacterClass> CHARACTERS = Arrays.asList(
        new CharacterClass("fighter", "Fighter", 120, 15, 20, 8, "fighter", 55, 300, "A balanced melee fighter with high HP and defense."),
        new CharacterClass("mage", "Mage", 80, 25, 18, 3, "mage", 70, 400, "A powerful spellcaster with high attack but low defense."),
        new CharacterClass("marksman", "Marksman", 90, 20, 22, 5, "marksman", 80, 350, "A ranged expert with high speed and precision."),
        new CharacterClass("explorer", "Explorer", 100, 12, 24, 6, "explorer", 50, 250, "A fast and agile rogue-type character."),
        new CharacterClass("healer", "Healer", 110, 18, 19, 10, "paladin", 55, 350, "A sturdy holy warrior with high defense.")
    );

    public static void getAllCharacters(Context ctx) {
        ctx.json(CHARACTERS);
    }

    public static void getCharacterById(Context ctx) {
        String id = ctx.pathParam("id");
        CharacterClass character = findById(id);
        if (character == null) {
            ctx.status(404).json(java.util.Map.of("error", "CHARACTER_NOT_FOUND", "message", "Character with id " + id + " not found", "status", 404));
            return;
        }
        ctx.json(character);
    }

    public static CharacterClass findById(String id) {
        return CHARACTERS.stream()
            .filter(c -> c.getId().equals(id))
            .findFirst()
            .orElse(null);
    }
}
