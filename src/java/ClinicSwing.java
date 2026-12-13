import javax.swing.SwingUtilities;

public final class ClinicSwing {
    private ClinicSwing() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new ClinicSwingFrame().setVisible(true));
    }
}
