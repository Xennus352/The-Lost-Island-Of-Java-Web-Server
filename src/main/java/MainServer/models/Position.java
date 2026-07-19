package MainServer.models;

public class Position {
    private double x;
    private double y;
    private String mapId;

    public Position() {}

    public Position(double x, double y, String mapId) {
        this.x = x;
        this.y = y;
        this.mapId = mapId;
    }

    public double getX() { return x; }
    public void setX(double x) { this.x = x; }
    public double getY() { return y; }
    public void setY(double y) { this.y = y; }
    public String getMapId() { return mapId; }
    public void setMapId(String mapId) { this.mapId = mapId; }
}
