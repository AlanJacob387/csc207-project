package view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import interface_adapter.login.LoginController;
import interface_adapter.login.LoginViewModel;

/**
 * Swing view for the Login page.
 *
 * A split page: the tinted court panel on the left (see {@link CourtSidePanel})
 * and the sign-in form on the right, with a line under it saying which store the
 * app is using and a link to the database settings.
 *
 * The Log in button calls the LoginController, and the page shows whatever
 * message the LoginViewModel holds; navigation is decided by the presenter,
 * so this view never switches pages itself.
 */
public class LoginView extends JPanel implements PropertyChangeListener {

    private static final long serialVersionUID = 1L;

    private static final int FORM_WIDTH = 360;

    private final JTextField usernameField = UiStyle.field(new JTextField(20));
    private final JPasswordField passwordField = UiStyle.field(new JPasswordField(20));
    private final MessageBanner messageBanner = new MessageBanner();
    private final JLabel storeLabel = UiStyle.label(" ", Font.PLAIN, 12, UiStyle.MUTED);
    private final StoreDot storeDot = new StoreDot();

    private final LoginViewModel viewModel;
    private LoginController controller;
    private Runnable onGoToSignup;
    private Runnable onOpenDatabaseSettings;

    /** Creates the page with a fresh view model. */
    public LoginView() {
        this(new LoginViewModel());
    }

    /**
     * Creates the page with the view model it observes.
     *
     * @param viewModel the login page state
     */
    public LoginView(LoginViewModel viewModel) {
        this.viewModel = viewModel;
        this.viewModel.addPropertyChangeListener(this);

        setLayout(new BorderLayout());
        setBackground(Color.WHITE);
        add(new CourtSidePanel("Schedules, attendance and team news in one place.", List.of(
                new CourtSidePanel.Point(LineIcon.Kind.CALENDAR,
                        "Practices and games on a shared calendar"),
                new CourtSidePanel.Point(LineIcon.Kind.CHECK, "Attendance and RSVPs for every event"),
                new CourtSidePanel.Point(LineIcon.Kind.MESSAGE,
                        "Announcements for players and parents"))), BorderLayout.WEST);

        // GridBagLayout keeps the form centred in whatever width is left.
        final JPanel right = new JPanel(new GridBagLayout());
        right.setBackground(Color.WHITE);
        right.add(buildForm());
        add(right, BorderLayout.CENTER);
        UiStyle.relayoutWhenShown(this);
    }

    private JComponent buildForm() {
        final JPanel column = UiStyle.clear(null);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));

        final JPanel form = new UiStyle.Column(FORM_WIDTH);

        form.add(UiStyle.label("Welcome back", Font.BOLD, 24, UiStyle.INK));
        form.add(UiStyle.gap(6));
        form.add(UiStyle.label("Sign in to continue.", Font.PLAIN, 14, UiStyle.MUTED));
        form.add(UiStyle.gap(22));
        form.add(UiStyle.fieldBlock("Username", usernameField));
        form.add(UiStyle.gap(16));
        form.add(UiStyle.fieldBlock("Password", passwordField));
        form.add(UiStyle.gap(16));
        form.add(messageBanner);
        form.add(UiStyle.gap(4));

        // "Log In" is the text the application flow tests press the button by.
        final JButton loginButton = UiStyle.primaryButton("Log In");
        loginButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, UiStyle.px(44)));
        loginButton.addActionListener(e -> onLogin());
        // Pressing Enter in the password field logs in too.
        passwordField.addActionListener(e -> onLogin());
        form.add(loginButton);
        form.add(UiStyle.gap(16));

        final JButton signupLink = UiStyle.linkButton("Create one");
        signupLink.addActionListener(e -> onGoToSignup());
        final JPanel signupRow = UiStyle.clear(new FlowLayout(FlowLayout.CENTER, UiStyle.px(4), 0));
        signupRow.add(UiStyle.label("No account yet?", Font.PLAIN, 14, UiStyle.MUTED));
        signupRow.add(signupLink);
        form.add(signupRow);

        column.add(form);
        column.add(UiStyle.gap(56));
        column.add(buildStoreLine());
        return column;
    }

    /** The rounded line that names the store, with the settings link. */
    private JComponent buildStoreLine() {
        final JPanel pill = new UiStyle.Card(new FlowLayout(FlowLayout.CENTER, UiStyle.px(8), UiStyle.px(6)), 14);
        pill.setAlignmentX(Component.CENTER_ALIGNMENT);
        pill.setBorder(UiStyle.pad(0, 6, 0, 6));

        final JButton settingsLink = UiStyle.linkButton("Database settings");
        settingsLink.setFont(UiStyle.font(Font.BOLD, 12));
        settingsLink.addActionListener(e -> {
            if (onOpenDatabaseSettings != null) {
                onOpenDatabaseSettings.run();
            }
        });

        pill.add(storeDot);
        pill.add(storeLabel);
        pill.add(UiStyle.label("·", Font.PLAIN, 12, UiStyle.FIELD_BORDER));
        pill.add(settingsLink);

        final JPanel holder = UiStyle.clear(new FlowLayout(FlowLayout.CENTER, 0, 0));
        holder.setAlignmentX(Component.CENTER_ALIGNMENT);
        holder.add(pill);
        return holder;
    }

    /**
     * Gives the page the controller to call when Log in is pressed.
     *
     * @param controller the login controller
     */
    public void setLoginController(LoginController controller) {
        this.controller = controller;
    }

    /**
     * Sets what happens when the user asks for the sign-up page.
     *
     * @param onGoToSignup the navigation callback
     */
    public void setOnGoToSignup(Runnable onGoToSignup) {
        this.onGoToSignup = onGoToSignup;
    }

    /**
     * Sets what happens when the user opens the database settings.
     *
     * @param onOpenDatabaseSettings the navigation callback
     */
    public void setOnOpenDatabaseSettings(Runnable onOpenDatabaseSettings) {
        this.onOpenDatabaseSettings = onOpenDatabaseSettings;
    }

    /**
     * Shows which store the app is using, so nobody has to guess whether they are
     * on the shared database or on a local file. The dot is green for the shared
     * database and amber for a file on this computer.
     *
     * @param description the store description, from AppDataStore.describe()
     */
    public void setStoreDescription(String description) {
        final boolean blank = description == null || description.isBlank();
        storeLabel.setText(blank ? " " : description);
        storeDot.setVisible(!blank);
        storeDot.colour = !blank && description.startsWith("Hosted") ? UiStyle.SUCCESS : UiStyle.AMBER;
        revalidate();
        repaint();
    }

    /**
     * Reads back the store description, for tests.
     *
     * @return the text in the store line
     */
    String storeDescription() {
        return storeLabel.getText();
    }

    /**
     * Shows a problem that happened before this page could open, such as a store
     * that could not be reached while the app was starting. It is shown in the
     * message line, so the user learns why signing in will fail.
     *
     * @param problem what to tell the user; blank clears the line
     */
    public void setStartupProblem(String problem) {
        messageBanner.showError(problem);
    }

    /**
     * Reads back the message line, so a test can check the startup problem.
     *
     * @return the text currently shown in the message line
     */
    String startupProblem() {
        return messageBanner.message();
    }

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        final String error = viewModel.getErrorMessage();
        if (!error.isEmpty()) {
            messageBanner.showError(error);
            return;
        }
        final String success = viewModel.getSuccessMessage();
        if (!success.isEmpty()) {
            messageBanner.showSuccess(success);
            return;
        }
        messageBanner.clear();
    }

    private void onLogin() {
        final String username = usernameField.getText().trim();
        final String password = new String(passwordField.getPassword());

        if (username.isEmpty() || password.isEmpty()) {
            messageBanner.showError("Please enter both username and password.");
            return;
        }

        messageBanner.clear();
        if (controller == null) {
            messageBanner.showError("Login is not wired up in this preview.");
            return;
        }
        controller.execute(username, password);
        passwordField.setText("");
    }

    private void onGoToSignup() {
        messageBanner.clear();
        if (onGoToSignup != null) {
            onGoToSignup.run();
        }
    }

    /** The small round dot in the store line. */
    private static final class StoreDot extends JComponent {

        private static final long serialVersionUID = 1L;

        private Color colour = UiStyle.AMBER;

        StoreDot() {
            UiStyle.size(this, 8, 8);
            setVisible(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            final Graphics2D g2 = UiStyle.smooth(g);
            g2.setColor(colour);
            g2.fillOval(0, 0, getWidth(), getHeight());
            g2.dispose();
        }
    }

    /** Standalone preview: run this class directly to see the page. */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            final JFrame frame = new JFrame("Login - Team Sports");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            final LoginView view = new LoginView();
            view.setStoreDescription("Local file: data/app-data.json");
            frame.setContentPane(view);
            frame.setSize(new Dimension(1100, 720));
            frame.setMinimumSize(new Dimension(900, 600));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
