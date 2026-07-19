package MainServer.models;

public class CharacterClass {
    private String id;
    private String name;
    private int hp;
    private int attack;
    private int speed;
    private Integer defense;
    private String assetFolder;
    private Integer attackRange;
    private Integer attackCooldown;
    private String description;

    public CharacterClass() {}

    public CharacterClass(String id, String name, int hp, int attack, int speed, Integer defense,
                          String assetFolder, Integer attackRange, Integer attackCooldown, String description) {
        this.id = id;
        this.name = name;
        this.hp = hp;
        this.attack = attack;
        this.speed = speed;
        this.defense = defense;
        this.assetFolder = assetFolder;
        this.attackRange = attackRange;
        this.attackCooldown = attackCooldown;
        this.description = description;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getHp() { return hp; }
    public void setHp(int hp) { this.hp = hp; }
    public int getAttack() { return attack; }
    public void setAttack(int attack) { this.attack = attack; }
    public int getSpeed() { return speed; }
    public void setSpeed(int speed) { this.speed = speed; }
    public Integer getDefense() { return defense; }
    public void setDefense(Integer defense) { this.defense = defense; }
    public String getAssetFolder() { return assetFolder; }
    public void setAssetFolder(String assetFolder) { this.assetFolder = assetFolder; }
    public Integer getAttackRange() { return attackRange; }
    public void setAttackRange(Integer attackRange) { this.attackRange = attackRange; }
    public Integer getAttackCooldown() { return attackCooldown; }
    public void setAttackCooldown(Integer attackCooldown) { this.attackCooldown = attackCooldown; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
