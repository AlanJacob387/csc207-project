package view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;

import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;

import entity.AccountRules;
import interface_adapter.Session;
import interface_adapter.change_password.ChangePasswordController;
import interface_adapter.change_password.ChangePasswordViewModel;

/**
 * Swing view for the Account page: who is signed in, and a form to change their
 * own password.
 *
 * The page only collects input and shows messages: the Change Password use case
 * decides whether the change is allowed, and it takes the username from the
 * current-user port rather than from this view. The profile card only shows what
 * the session already holds.
 *
 * The page is created once and reused across sessions, so it watches the
 * session and empties itself whenever the signed-in user changes. Otherwise a
 * password draft typed by one user could be submitted by the next one.
 */
public class ChangePasswordView extends JPanel implements PropertyChangeListener {

    private static final long serialVersionUID = 1L;

    private final ChangePasswordViewModel viewModel;
    private final Session session;
    private ChangePasswordController controller;

    private final JPasswordField currentPasswordField = UiStyle.field(new JPasswordField(18));
    private final JPasswordField newPasswordField = UiStyle.field(new JPasswordField(18));
    private final JPasswordField repeatNewPasswordField = UiStyle.field(new JPasswordField(18));
    private final MessageBanner messageBanner = new MessageBanner();

    private final InitialsAvatar avatar = new InitialsAvatar(64, 22);
    private final JLabel nameLabel = UiStyle.label(" ", Font.BOLD, 18, UiStyle.INK);
    private final JLabel usernameLabel = UiStyle.label(" ", Font.PLAIN, 13, UiStyle.MUTED);
    private final RoleBadge roleBadge = new RoleBadge(null);

    /**
     * Creates the page.
     *
     * @param viewModel the account page state
     * @param session   who is signed in, so the form can be cleared on a change
     */
    public ChangePasswordView(ChangePasswordViewModel viewModel, Session session) {
        this.viewModel = viewModel;
        this.session = session;
        this.viewModel.addPropertyChangeListener(this);
        session.addPropertyChangeListener(this::onSessionChanged);

        // The header and the cards sit together in the middle of the page, so a
        // tall window shows even space around them instead of an empty lower half.
        setLayout(new GridBagLayout());
        setBackground(UiStyle.PAGE);
        setBorder(UiStyle.pad(28, 32, 28, 32));

        final JPanel block = UiStyle.stack();
        block.add(buildHeader());
        block.add(UiStyle.gap(20));
        block.add(buildCards());
        add(block);

        showProfile();
        UiStyle.relayoutWhenShown(this);
    }

    /**
     * Gives the page the controller to call when the button is pressed.
     *
     * @param controller the change password controller
     */
    public void setChangePasswordController(ChangePasswordController controller) {
        this.controller = controller;
    }

    private JComponent buildHeader() {
        final JPanel header = UiStyle.stack();
        header.add(UiStyle.label("Account", Font.BOLD, 24, UiStyle.INK));
        header.add(UiStyle.gap(4));
        header.add(UiStyle.label("Your profile and password.", Font.PLAIN, 14, UiStyle.MUTED));
        return header;
    }

    /** The profile card and the password card side by side, top aligned. */
    private JComponent buildCards() {
        final JPanel row = UiStyle.clear(null);
        row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
        row.add(buildProfileCard());
        row.add(UiStyle.hgap(20));
        row.add(buildPasswordCard());
        return row;
    }

    private JComponent buildProfileCard() {
        final JPanel card = new UiStyle.FixedWidthCard(new BorderLayout(), 12, 300);
        card.setBorder(UiStyle.pad(24, 24, 24, 24));
        card.setAlignmentY(Component.TOP_ALIGNMENT);
        final JPanel content = UiStyle.stack();
        avatar.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(avatar);
        content.add(UiStyle.gap(14));
        content.add(nameLabel);
        content.add(UiStyle.gap(2));
        content.add(usernameLabel);
        content.add(UiStyle.gap(12));
        final JPanel badgeRow = UiStyle.clear(new FlowLayout(FlowLayout.LEFT, 0, 0));
        badgeRow.add(roleBadge);
        content.add(badgeRow);
        content.add(UiStyle.gap(16));
        content.add(UiStyle.label("Only an administrator can change your role.",
                Font.PLAIN, 12, UiStyle.MUTED));
        card.add(content, BorderLayout.NORTH);
        return card;
    }

    private JComponent buildPasswordCard() {
        final JPanel card = new UiStyle.FixedWidthCard(new BorderLayout(), 12, 560);
        card.setBorder(UiStyle.pad(24, 24, 24, 24));
        card.setAlignmentY(Component.TOP_ALIGNMENT);
        final JPanel form = UiStyle.stack();
        form.add(UiStyle.label("Change password", Font.BOLD, 16, UiStyle.INK));
        form.add(UiStyle.gap(18));
        form.add(UiStyle.fieldBlock("Current password", currentPasswordField));
        form.add(UiStyle.gap(14));

        final JPanel pair = UiStyle.clear(new GridLayout(1, 2, UiStyle.px(14), 0));
        pair.add(UiStyle.fieldBlock("New password", newPasswordField));
        pair.add(UiStyle.fieldBlock("Repeat new password", repeatNewPasswordField));
        form.add(pair);
        form.add(UiStyle.gap(6));
        form.add(UiStyle.label("At least " + AccountRules.PASSWORD_MIN + " characters.",
                Font.PLAIN, 12, UiStyle.MUTED));
        form.add(UiStyle.gap(16));
        form.add(messageBanner);
        form.add(UiStyle.gap(4));

        final JButton changeButton = UiStyle.primaryButton("Change password");
        changeButton.addActionListener(e -> onChange());
        // Enter in the last field submits too.
        repeatNewPasswordField.addActionListener(e -> onChange());
        final JPanel buttonRow = UiStyle.clear(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttonRow.add(changeButton);
        form.add(buttonRow);

        card.add(form, BorderLayout.NORTH);
        return card;
    }

    /** Fills the profile card from the session, or empties it when nobody is signed in. */
    private void showProfile() {
        final String username = session.getCurrentUsername();
        final boolean signedIn = username != null && !username.isEmpty();
        final String displayName = signedIn ? session.getDisplayName() : "";
        avatar.show(displayName, signedIn ? username : "", true);
        nameLabel.setText(signedIn && displayName != null && !displayName.isBlank()
                ? displayName : signedIn ? username : "Not signed in");
        usernameLabel.setText(signedIn ? username : " ");
        roleBadge.show(signedIn ? session.getCurrentRole() : null);
    }

    /**
     * Reacts to the session changing: signs in, signs out, or a different user.
     *
     * @param evt the property change from the session
     */
    private void onSessionChanged(PropertyChangeEvent evt) {
        if ("session".equals(evt.getPropertyName())) {
            reset();
            showProfile();
        }
    }

    /**
     * Empties the three fields and any message left over from the previous user.
     *
     * The view model alone cannot do this, because the page shows nothing when
     * both of its messages are empty and the typed text would stay put.
     */
    public void reset() {
        currentPasswordField.setText("");
        newPasswordField.setText("");
        repeatNewPasswordField.setText("");
        messageBanner.clear();
        viewModel.clear();
    }

    /** Presses the button: hands the three fields to the use case. */
    void onChange() {
        if (controller == null) {
            messageBanner.showError("Change password is not wired up in this preview.");
            return;
        }
        messageBanner.clear();
        controller.execute(
                new String(currentPasswordField.getPassword()),
                new String(newPasswordField.getPassword()),
                new String(repeatNewPasswordField.getPassword()));
    }

    // ------------------------------------------------------------------
    // Test seams: package-private so tests can drive the page without a mouse.
    // ------------------------------------------------------------------

    /**
     * Types into the three fields the way a user would.
     *
     * @param current           text for the current password field
     * @param newPassword       text for the new password field
     * @param repeatNewPassword text for the repeat field
     */
    void typePasswords(String current, String newPassword, String repeatNewPassword) {
        currentPasswordField.setText(current);
        newPasswordField.setText(newPassword);
        repeatNewPasswordField.setText(repeatNewPassword);
    }

    /**
     * Reads back what is currently typed in the three fields.
     *
     * @return the current, new and repeated password, in that order
     */
    String[] typedPasswords() {
        return new String[] {
            new String(currentPasswordField.getPassword()),
            new String(newPasswordField.getPassword()),
            new String(repeatNewPasswordField.getPassword()),
        };
    }

    /**
     * Reads back the profile card as one line, for tests.
     *
     * @return the name, the username and the role shown
     */
    String profile() {
        return nameLabel.getText() + " | " + usernameLabel.getText() + " | "
                + (roleBadge.isVisible() ? roleBadge.getText() : "");
    }

    /**
     * Reads back the message line, for tests.
     *
     * @return the message shown, or a single space
     */
    String status() {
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
            currentPasswordField.setText("");
            newPasswordField.setText("");
            repeatNewPasswordField.setText("");
            return;
        }
        messageBanner.clear();
    }
}
