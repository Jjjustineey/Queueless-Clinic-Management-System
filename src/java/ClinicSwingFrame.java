import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

public final class ClinicSwingFrame extends JFrame {
    private final ClinicWorkflow application;
    private final JLabel statusLabel = new JLabel("Ready. Run the main clinic flow to load records.");

    private final DefaultTableModel patientModel = tableModel(
            "Patient ID", "Name", "Category", "Username", "Email", "Mobile");
    private final DefaultTableModel appointmentModel = tableModel(
            "Appointment ID", "Date", "Time", "Patient", "Service", "Doctor", "Status");
    private final DefaultTableModel queueModel = tableModel(
            "Queue", "Position", "Patient", "Appointment", "Status", "Estimate");
    private final DefaultTableModel scheduleModel = tableModel(
            "Day", "Opening", "Closing", "Lunch Break", "Available Slots");
    private final JTabbedPane contentTabs = new JTabbedPane();

    public ClinicSwingFrame() {
        this(new ClinicWorkflow());
    }

    public ClinicSwingFrame(ClinicWorkflow application) {
        super("Queueless Clinic Management System");
        this.application = application;
        buildInterface();
        refreshRecords();
    }

    private void buildInterface() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(980, 680));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(new Color(33, 111, 96));
        header.setBorder(BorderFactory.createEmptyBorder(16, 22, 16, 22));

        JLabel title = new JLabel("Queueless Clinic Management System");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 22f));
        title.setForeground(Color.WHITE);

        JLabel subtitle = new JLabel(
                "<html><b>Rural Health Unit of Bulan</b><br>"
                        + "Your Health, Our Priority. To Give People the Opportunity for a Healthy Tomorrow."
                        + "</html>");
        subtitle.setForeground(new Color(235, 248, 245));
        header.add(title, BorderLayout.NORTH);
        header.add(subtitle, BorderLayout.SOUTH);

        JPanel navigation = new JPanel(new GridLayout(2, 4, 8, 8));
        navigation.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        navigation.add(actionButton("Run Main Flow", this::runMainFlow));
        navigation.add(actionButton("View Patients", () -> showTab(0)));
        navigation.add(actionButton("View Appointments", () -> showTab(1)));
        navigation.add(actionButton("View Queue", () -> showTab(2)));
        navigation.add(actionButton("View Clinic Schedule", () -> showTab(3)));
        navigation.add(actionButton("Call Next Patient", this::callNextPatient));
        navigation.add(actionButton("Complete Consultation", this::completeConsultation));
        navigation.add(actionButton("Refresh Records", this::refreshRecords));

        JPanel top = new JPanel(new BorderLayout());
        top.add(header, BorderLayout.NORTH);
        top.add(navigation, BorderLayout.CENTER);

        contentTabs.addTab("Patients", scrollTable(patientModel));
        contentTabs.addTab("Appointments", scrollTable(appointmentModel));
        contentTabs.addTab("Queue", scrollTable(queueModel));
        contentTabs.addTab("Clinic Schedule", scrollTable(scheduleModel));

        JPanel statusPanel = new JPanel(new BorderLayout());
        statusPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(210, 220, 218)),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)));
        statusLabel.setForeground(new Color(50, 70, 66));
        statusPanel.add(statusLabel, BorderLayout.WEST);

        JButton exitButton = new JButton("Exit");
        exitButton.addActionListener(event -> {
            int choice = JOptionPane.showConfirmDialog(
                    this, "Exit Queueless Clinic Management System?", "Confirm Exit",
                    JOptionPane.YES_NO_OPTION);
            if (choice == JOptionPane.YES_OPTION) {
                dispose();
            }
        });
        JPanel statusActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        statusActions.setOpaque(false);
        statusActions.add(exitButton);
        statusPanel.add(statusActions, BorderLayout.EAST);

        add(top, BorderLayout.NORTH);
        add(contentTabs, BorderLayout.CENTER);
        add(statusPanel, BorderLayout.SOUTH);
    }

    private JButton actionButton(String text, Runnable action) {
        JButton button = new JButton(text);
        button.setFont(button.getFont().deriveFont(Font.BOLD, 13f));
        button.setBackground(new Color(236, 246, 243));
        button.setForeground(new Color(28, 91, 78));
        button.setFocusPainted(false);
        button.addActionListener(event -> action.run());
        return button;
    }

    private JScrollPane scrollTable(DefaultTableModel model) {
        JTable table = new JTable(model);
        table.setRowHeight(24);
        table.setFillsViewportHeight(true);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(Font.BOLD));
        return new JScrollPane(table);
    }

    private static DefaultTableModel tableModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private void showTab(int index) {
        refreshRecords();
        contentTabs.setSelectedIndex(index);
    }

    private void runMainFlow() {
        try {
            application.run();
            String result = application.getMainFlowResult();
            refreshRecords();
            JOptionPane.showMessageDialog(
                    this,
                    result,
                    "Success",
                    JOptionPane.INFORMATION_MESSAGE);
            setStatus("Main clinic flow completed successfully.");
        } catch (RuntimeException exception) {
            showError(exception);
        }
    }

    private void callNextPatient() {
        try {
            String result = application.callNext();
            refreshRecords();
            JOptionPane.showMessageDialog(this, result, "Queue Updated",
                    JOptionPane.INFORMATION_MESSAGE);
            setStatus(result);
        } catch (RuntimeException exception) {
            showError(exception);
        }
    }

    private void completeConsultation() {
        try {
            String result = application.completeConsultation();
            refreshRecords();
            JOptionPane.showMessageDialog(this, result, "Consultation Completed",
                    JOptionPane.INFORMATION_MESSAGE);
            setStatus(result);
        } catch (RuntimeException exception) {
            showError(exception);
        }
    }

    private void refreshRecords() {
        patientModel.setRowCount(0);
        appointmentModel.setRowCount(0);
        queueModel.setRowCount(0);
        scheduleModel.setRowCount(0);

        if (application.isStarted()) {
            Patient patient = application.getPatient();
            patientModel.addRow(new Object[] {
                    patient.getId(), patient.getFullName(), patient.getCategory(),
                    patient.getUsername(), patient.getEmail(), patient.getMobile()
            });

            for (Appointment appointment : application.getAppointments()) {
                appointmentModel.addRow(new Object[] {
                        appointment.getAppointmentId(),
                        appointment.getDate(),
                        appointment.getTime(),
                        appointment.getPatient() == null ? "" : appointment.getPatient().getFullName(),
                        appointment.getMedicalService() == null ? "" : appointment.getMedicalService().getName(),
                        appointment.getDoctor() == null ? "" : appointment.getDoctor().getFullName(),
                        appointment.getStatus()
                });
            }

            for (QueueEntry queue : application.getQueueEntries()) {
                queueModel.addRow(new Object[] {
                        "Q" + queue.getQueueNumber(),
                        queue.getQueuePosition(),
                        queue.getPatient() == null ? "" : queue.getPatient().getFullName(),
                        queue.getAppointment() == null ? "" : queue.getAppointment().getAppointmentId(),
                        queue.getStatus(),
                        queue.getWaitingEstimate()
                });
            }
        }

        AppointmentSlotPolicy policy = application.getAppointmentSlotPolicy();
        if (policy != null) {
            for (ClinicScheduleInfo schedule : policy.scheduleInformation()) {
                scheduleModel.addRow(new Object[] {
                        schedule.day(),
                        schedule.openingTime(),
                        schedule.closingTime(),
                        schedule.lunchBreak(),
                        schedule.availableSlots()
                });
            }
        }

        int total = patientModel.getRowCount()
                + appointmentModel.getRowCount()
                + queueModel.getRowCount();
        if (!application.isStarted()) {
            setStatus("Ready. 0 loaded clinic records.");
        } else {
            setStatus("Records refreshed: " + total
                    + " patient, appointment, and queue rows.");
        }
    }

    private void showError(RuntimeException exception) {
        String message = exception.getMessage();
        if (message == null || message.isBlank()) {
            message = "The application could not complete the operation.";
        }
        JOptionPane.showMessageDialog(
                this,
                message,
                "Unable to Complete Operation",
                JOptionPane.ERROR_MESSAGE);
        setStatus("Error: " + message);
    }

    private void setStatus(String text) {
        statusLabel.setText(text);
    }
}
