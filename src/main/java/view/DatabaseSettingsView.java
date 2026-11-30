package view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

import interface_adapter.database_settings.DatabaseSettingsController;
import interface_adapter.database_settings.DatabaseSettingsViewModel;

/**
 * Page where the user connects the app to the shared database, without a
 * terminal.
 *
 * It is opened from the sign-in page, so it shares that page's split layout
 * (see {@link CourtSidePanel}). It only collects text and shows what the view
 * model carries: the URL to start from and the sentence that explains the last
 * check or save. What counts as acceptable settings, and how a failure is worded,
 * live in the use case, so this page cannot disagree with the store about either.
 */
public class DatabaseSettingsView extends JPanel implements PropertyChangeListener {

    private static final long serialVersionUID = 1L;

    private static final int FORM_WIDTH = 420;

    private final JTextField urlField = UiStyle.field(new JTextField(30));
    private final JPasswordField keyField = UiStyle.field(new JPasswordField(30));
    private final MessageBanner messageBanner = new MessageBanner();
    private final DatabaseSettingsViewModel viewModel;

    private DatabaseSettingsController controller;
    private Runnable onBackToLogin;

    /**
     * Creates the page.
     *
     * @param viewModel the page state: what to start with and what happened last
     */
    public DatabaseSettingsView(DatabaseSettingsViewModel viewModel) {
        this.viewModel = viewModel;
        this.viewModel.addPropertyChangeListener(this);

        setLayout(new BorderLayout());
        setBackground(Color.WHITE);
        add(new CourtSidePanel("Connect to your team's shared database.", List.of(
                new CourtSidePanel.Point(LineIcon.Kind.CHECK,
                        "Copy both values from Supabase: Settings, API Keys"),
                new CourtSidePanel.Point(LineIcon.Kind.LOCK,
                        "The key is stored on this computer only"))), BorderLayout.WEST);

        final JPanel right = new JPanel(new GridBagLayout());
        right.setBackground(Color.WHITE);
        right.add(buildForm());
        add(right, BorderLayout.CENTER);
        UiStyle.relayoutWhenShown(this);
    }

    /**
     * Gives the page the controller its two buttons call.
     *
     * @param controller the Database Settings controller
     */
    public void setController(DatabaseSettingsController controller) {
        this.controller = controller;
    }

    /**
     * Sets what happens when the user goes back to the sign-in page.
     *
     * @param onBackToLogin the navigation callback
     */
    public void setOnBackToLogin(Runnable onBackToLogin) {
        this.onBackToLogin = onBackToLogin;
    }

    /**
     * Fills in the settings the use case reports, and shows its outcome.
     *
     * The URL is only written when the use case has settings to show, so a result
     * arriving while the user is typing cannot overwrite what they typed.
     *
     * @param evt the change
     */
    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        if ("settings".equals(evt.getPropertyName())) {
            urlField.setText(viewModel.getCurrentUrl());
        }
        else if ("result".equals(evt.getPropertyName())) {
            if (viewModel.isSuccess()) {
                messageBanner.showSuccess(viewModel.getMessage());
            }
            else {
                messageBanner.showError(viewModel.getMessage());
            }
        }
    }

    // ------------------------------------------------------------------
    // Layout
    // ------------------------------------------------------------------

    private JComponent buildForm() {
        final JPanel form = new UiStyle.Column(FORM_WIDTH);

        form.add(UiStyle.label("Database connection", Font.BOLD, 24, UiStyle.INK));
        form.add(UiStyle.gap(6));
        form.add(UiStyle.label("Paste the project URL and the publishable key.",
                Font.PLAIN, 14, UiStyle.MUTED));
        form.add(UiStyle.gap(22));
        form.add(UiStyle.fieldBlock("Project URL", urlField));
        form.add(UiStyle.gap(6));
        form.add(hint("For example https://your-project.supabase.co"));
        form.add(UiStyle.gap(16));
        form.add(UiStyle.fieldBlock("Publishable key", keyField));
        form.add(UiStyle.gap(6));
        form.add(hint("Starts with sb_publishable_. Never paste the secret key here."));
        form.add(UiStyle.gap(16));
        form.add(messageBanner);
        form.add(UiStyle.gap(4));

        final JButton testButton = UiStyle.secondaryButton("Test connection");
        testButton.addActionListener(e -> onTest());
        final JButton saveButton = UiStyle.primaryButton("Save");
        saveButton.addActionListener(e -> onSave());
        final JPanel buttons = UiStyle.clear(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttons.add(testButton);
        buttons.add(UiStyle.hgap(10));
        buttons.add(saveButton);
        form.add(buttons);
        form.add(UiStyle.gap(20));

        final JButton back = UiStyle.linkButton("Back to log in");
        back.addActionListener(e -> clickBackToLogin());
        final JPanel backRow = UiStyle.clear(new FlowLayout(FlowLayout.LEFT, 0, 0));
        backRow.add(back);
        form.add(backRow);
        return form;
    }

    private static JComponent hint(String text) {
        return UiStyle.label(text, Font.PLAIN, 12, UiStyle.MUTED);
    }

    // ------------------------------------------------------------------
    // Behaviour
    // ------------------------------------------------------------------

    /** Presses Test connection: checks the typed values without saving them. */
    void onTest() {
        if (controller == null) {
            messageBanner.showError("Connection testing is not wired up in this preview.");
            return;
        }
        messageBanner.showInfo("Testing...");
        controller.test(urlField.getText().trim(), new String(keyField.getPassword()).trim());
    }

    /** Presses Save: stores the typed values for this user. */
    void onSave() {
        if (controller == null) {
            messageBanner.showError("Saving is not wired up in this preview.");
            return;
        }
        controller.save(urlField.getText().trim(), new String(keyField.getPassword()).trim());
    }

    // ------------------------------------------------------------------
    // Test seams: package-private so tests can drive the page without a mouse.
    // ------------------------------------------------------------------

    /**
     * Types settings the way a user would.
     *
     * @param url the project URL
     * @param key the publishable key
     */
    void typeSettings(String url, String key) {
        urlField.setText(url);
        keyField.setText(key);
    }

    /**
     * Reads back the status line.
     *
     * @return the message currently shown
     */
    String status() {
        return messageBanner.message();
    }

    /**
     * Reads back the URL field, so a test can check that the page starts with the
     * project already configured.
     *
     * @return the URL currently typed
     */
    String typedUrl() {
        return urlField.getText();
    }

    /** Presses Save the way a test would. */
    void clickSave() {
        onSave();
    }

    /** Presses Test connection the way a test would. */
    void clickTest() {
        onTest();
    }

    /** Presses Back to log in the way a test would. */
    void clickBackToLogin() {
        messageBanner.clear();
        if (onBackToLogin != null) {
            onBackToLogin.run();
        }
    }
}
