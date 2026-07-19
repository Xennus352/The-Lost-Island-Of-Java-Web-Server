package MainServer.models;

public class PlayerMoveData {
    private double x;
    private double y;
    private String direction;
    private boolean running;
    private long timestamp;

    public PlayerMoveData() {}

    public double getX() { return x; }
    public void setX(double x) { this.x = x; }
    public double getY() { return y; }
    public void setY(double y) { this.y = y; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public boolean isRunning() { return running; }
    public void setRunning(boolean running) { this.running = running; }
    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
}
