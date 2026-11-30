package view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.Box;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.JToggleButton;

import entity.AccountRules;
import entity.Role;
import interface_adapter.signup.SignupController;
import interface_adapter.signup.SignupViewModel;

/**
 * Swing view for the Sign Up page.
 *
 * The same split layout as the Login page (see {@link CourtSidePanel}), so the
 * two read as one app. The role choices are whatever the view model carries, and
 * the model asks {@link Role#selfAssignableNames()} - so this page holds no opinion
 * about who may sign up, and the use case refuses an administrative role even if
 * something bypasses the page.
 *
 * The view only collects input and shows messages: every decision is made by
 * the Sign Up use case.
 */
public class SignupView extends JPanel implements PropertyChangeListener {

    private static final long serialVersionUID = 1L;

    private static final int FORM_WIDTH = 400;

    private final SignupViewModel viewModel;
    private SignupController controller;
    private Runnable onBackToLogin;

    private final JTextField usernameField = UiStyle.field(new JTextField(18));
    private final JTextField displayNameField = UiStyle.field(new JTextField(18));
    private final JPasswordField passwordField = UiStyle.field(new JPasswordField(18));
    private final JPasswordField repeatPasswordField = UiStyle.field(new JPasswordField(18));
    /** One choice per offered role, keyed by the role name the use case expects. */
    private final Map<String, JToggleButton> roleChoices = new LinkedHashMap<>();
    private final MessageBanner messageBanner = new MessageBanner();

    /**
     * Creates the page.
     *
     * @param viewModel the sign-up page state, including the roles it may offer
     */
    public SignupView(SignupViewModel viewModel) {
        this.viewModel = viewModel;
        this.viewModel.addPropertyChangeListener(this);

        setLayout(new BorderLayout());
        setBackground(Color.WHITE);
        add(new CourtSidePanel("Join your team.", List.of(
                new CourtSidePanel.Point(LineIcon.Kind.PERSON, "Sign up as a coach, player or parent"),
                new CourtSidePanel.Point(LineIcon.Kind.LOCK,
                        "Your password is stored hashed, never as typed"))), BorderLayout.WEST);

        final JPanel right = new JPanel(new GridBagLayout());
        right.setBackground(Color.WHITE);
        right.add(buildForm(viewModel.getRoleChoices()));
        add(right, BorderLayout.CENTER);
        UiStyle.relayoutWhenShown(this);
    }

    /**
     * The role the picker currently shows.
     *
     * A seam for the test that checks the default and that the picker follows the
     * view model, so the test does not have to reach into the component tree.
     *
     * @return the selected role name
     */
    String selectedRoleName() {
        for (Map.Entry<String, JToggleButton> choice : roleChoices.entrySet()) {
            if (choice.getValue().isSelected()) {
                return choice.getKey();
            }
        }
        return "";
    }

    /**
     * Gives the page the controller to call when Create account is pressed.
     *
     * @param controller the signup controller
     */
    public void setSignupController(SignupController controller) {
        this.controller = controller;
    }

    /**
     * Sets what happens when the user asks to go back to the login page.
     *
     * @param onBackToLogin the navigation callback
     */
    public void setOnBackToLogin(Runnable onBackToLogin) {
        this.onBackToLogin = onBackToLogin;
    }

    // ------------------------------------------------------------------
    // Form
    // ------------------------------------------------------------------
    private JComponent buildForm(List<String> roleNames) {
        final JPanel form = new UiStyle.Column(FORM_WIDTH);

        form.add(UiStyle.label("Create an account", Font.BOLD, 24, UiStyle.INK));
        form.add(UiStyle.gap(6));
        form.add(UiStyle.label("It takes a minute. You can change your password later.",
                Font.PLAIN, 14, UiStyle.MUTED));
        form.add(UiStyle.gap(20));

        form.add(pair(UiStyle.fieldBlock("Username", usernameField),
                UiStyle.fieldBlock("Display name (optional)", displayNameField)));
        form.add(UiStyle.gap(6));
        form.add(hint(AccountRules.USERNAME_MIN + " to " + AccountRules.USERNAME_MAX
                + " letters, digits, dots, underscores or hyphens."));
        form.add(UiStyle.gap(16));

        form.add(UiStyle.label("I am a", Font.BOLD, 13, UiStyle.INK));
        form.add(UiStyle.gap(6));
        form.add(buildRoleChoices(roleNames));
        form.add(UiStyle.gap(16));

        form.add(pair(UiStyle.fieldBlock("Password", passwordField),
                UiStyle.fieldBlock("Repeat password", repeatPasswordField)));
        form.add(UiStyle.gap(6));
        form.add(hint("At least " + AccountRules.PASSWORD_MIN + " characters."));
        form.add(UiStyle.gap(16));

        form.add(messageBanner);
        form.add(UiStyle.gap(4));

        final JButton createButton = UiStyle.primaryButton("Create account");
        createButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, UiStyle.px(44)));
        createButton.addActionListener(e -> onCreate());
        form.add(createButton);
        form.add(UiStyle.gap(16));

        final JButton loginLink = UiStyle.linkButton("Log in");
        loginLink.addActionListener(e -> onBack());
        final JPanel loginRow = UiStyle.clear(new FlowLayout(FlowLayout.CENTER, UiStyle.px(4), 0));
        loginRow.add(UiStyle.label("Already have an account?", Font.PLAIN, 14, UiStyle.MUTED));
        loginRow.add(loginLink);
        form.add(loginRow);
        return form;
    }

    /** One toggle per offered role, starting on PLAYER, the least-privileged role. */
    private JComponent buildRoleChoices(List<String> roleNames) {
        final JPanel row = UiStyle.clear(new GridLayout(1, Math.max(1, roleNames.size()), UiStyle.px(8), 0));
        final ButtonGroup group = new ButtonGroup();
        for (String name : roleNames) {
            final JToggleButton choice = UiStyle.choice(displayName(name));
            group.add(choice);
            roleChoices.put(name, choice);
            row.add(choice);
        }
        final JToggleButton start = roleChoices.containsKey(Role.PLAYER.name())
                ? roleChoices.get(Role.PLAYER.name())
                : roleChoices.values().stream().findFirst().orElse(null);
        if (start != null) {
            start.setSelected(true);
        }
        return row;
    }

    /** COACH becomes Coach, for the choice's text; the value sent stays the role name. */
    private static String displayName(String roleName) {
        final String lower = roleName.toLowerCase(Locale.ROOT);
        return lower.isEmpty() ? lower : Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    private static JComponent pair(JComponent left, JComponent right) {
        final JPanel row = UiStyle.clear(new GridLayout(1, 2, UiStyle.px(14), 0));
        row.add(left);
        row.add(right);
        return row;
    }

    private static JComponent hint(String text) {
        return UiStyle.label(text, Font.PLAIN, 12, UiStyle.MUTED);
    }

    // ------------------------------------------------------------------
    // Actions
    // ------------------------------------------------------------------
    private void onCreate() {
        if (controller == null) {
            messageBanner.showError("Sign up is not wired up in this preview.");
            return;
        }
        messageBanner.clear();
        controller.execute(
                usernameField.getText().trim(),
                new String(passwordField.getPassword()),
                new String(repeatPasswordField.getPassword()),
                displayNameField.getText().trim(),
                selectedRoleName());
    }

    private void onBack() {
        messageBanner.clear();
        if (onBackToLogin != null) {
            onBackToLogin.run();
        }
    }

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        final String error = viewModel.getErrorMessage();
        if (error.isEmpty()) {
            messageBanner.clear();
        }
        else {
            messageBanner.showError(error);
        }
    }
}
