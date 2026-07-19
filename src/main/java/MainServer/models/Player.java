package MainServer.models;

public class Player {
    private String id;
    private String username;
    private String characterId;
    private int level;
    private int experience;
    private int maxExperience;
    private int hp;
    private int maxHp;
    private int attack;
    private int defense;
    private int kills;
    private Position position;

    public Player() {}

    public Player(String id, String username, String characterId, int level, int experience,
                  int maxExperience, int hp, int maxHp, int attack, int defense, int kills, Position position) {
        this.id = id;
        this.username = username;
        this.characterId = characterId;
        this.level = level;
        this.experience = experience;
        this.maxExperience = maxExperience;
        this.hp = hp;
        this.maxHp = maxHp;
        this.attack = attack;
        this.defense = defense;
        this.kills = kills;
        this.position = position;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getCharacterId() { return characterId; }
    public void setCharacterId(String characterId) { this.characterId = characterId; }
    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }
    public int getExperience() { return experience; }
    public void setExperience(int experience) { this.experience = experience; }
    public int getMaxExperience() { return maxExperience; }
    public void setMaxExperience(int maxExperience) { this.maxExperience = maxExperience; }
    public int getHp() { return hp; }
    public void setHp(int hp) { this.hp = hp; }
    public int getMaxHp() { return maxHp; }
    public void setMaxHp(int maxHp) { this.maxHp = maxHp; }
    public int getAttack() { return attack; }
    public void setAttack(int attack) { this.attack = attack; }
    public int getDefense() { return defense; }
    public void setDefense(int defense) { this.defense = defense; }
    public int getKills() { return kills; }
    public void setKills(int kills) { this.kills = kills; }
    public Position getPosition() { return position; }
    public void setPosition(Position position) { this.position = position; }
}
