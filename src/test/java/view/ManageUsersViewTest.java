package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import entity.Role;
import entity.User;
import interface_adapter.Session;
import interface_adapter.manage_users.ChangeUserRoleController;
import interface_adapter.manage_users.CreateUserController;
import interface_adapter.manage_users.DeactivateUserController;
import interface_adapter.manage_users.ListAccountsController;
import interface_adapter.manage_users.ManageUsersViewModel;
import interface_adapter.manage_users.ReactivateUserController;
import use_case.manage_users.ChangeUserRoleInputBoundary;
import use_case.manage_users.CreateUserInputBoundary;
import use_case.manage_users.DeactivateUserInputBoundary;
import use_case.manage_users.ListAccountsInputBoundary;
import use_case.manage_users.ManageUsersOutputData;
import use_case.manage_users.ReactivateUserInputBoundary;

/**
 * Tests the administrator page: what each row and the New account form pass to
 * the use cases, what the table and the counts show, and where a refusal or a
 * success appears. The use cases are recording fakes here, so the page is tested
 * on its own.
 */
class ManageUsersViewTest {

    private final List<String> calls = new ArrayList<>();
    private Session session;
    private ManageUsersViewModel viewModel;
    private ManageUsersView view;

    @BeforeEach
    void setUp() {
        final CreateUserInputBoundary create = inputData -> calls.add("create:"
                + inputData.getUsername() + "|" + inputData.getDisplayName() + "|"
                + inputData.getPassword() + "|" + inputData.getRoleName());
        final ChangeUserRoleInputBoundary change = inputData -> calls.add("role:"
                + inputData.getUsername() + "|" + inputData.getRoleName());
        final DeactivateUserInputBoundary deactivate = inputData ->
                calls.add("deactivate:" + inputData.getUsername());
        final ReactivateUserInputBoundary reactivate = inputData ->
                calls.add("reactivate:" + inputData.getUsername());
        final ListAccountsInputBoundary list = () -> calls.add("list");

        session = new Session();
        viewModel = new ManageUsersViewModel();
        view = new ManageUsersView(
                new ListAccountsController(list),
                new CreateUserController(create),
                new ChangeUserRoleController(change),
                new DeactivateUserController(deactivate),
                new ReactivateUserController(reactivate),
                viewModel, session);
    }

    @Test
    void refreshAsksForTheAccountList() {
        view.clickRefresh();

        assertEquals(List.of("list"), calls);
    }

    @Test
    void signingInAsAnAdministratorLoadsTheList() {
        session.setCurrentUser(new User("admin1", "pw", "Ada Admin", Role.ADMIN));

        assertEquals(List.of("list"), calls);
    }

    @Test
    void signingInAsAnyoneElseEmptiesThePageAndLeavesTheDecisionToTheUseCase() {
        showAccounts(new User("admin1", "pw", "Ada Admin", Role.ADMIN));

        session.setCurrentUser(new User("player1", "pw", "Pat Player", Role.PLAYER));

        assertEquals(List.of("list"), calls,
                "the page asks for the list; whether this caller may read it is the "
                        + "use case's decision, not the view's");
        assertTrue(view.listedAccounts().contains("No accounts"), view.listedAccounts());
    }

    // ------------------------------------------------------------------
    // New account form
    // ------------------------------------------------------------------

    @Test
    void newAccountOpensTheFormAndCancelClosesIt() {
        assertFalse(view.isCreateFormOpen());

        view.clickNewAccount();
        assertTrue(view.isCreateFormOpen());

        view.clickCancelCreate();
        assertFalse(view.isCreateFormOpen());
        assertTrue(calls.isEmpty(), "opening and cancelling the form sends nothing");
    }

    @Test
    void creatingAnAccountPassesEveryTypedValue() {
        view.clickNewAccount();
        view.typeNewAccount("player9", "Pat Nine", "secret", "secret");
        view.selectNewRole("COACH");

        view.clickCreate();

        assertEquals(List.of("create:player9|Pat Nine|secret|COACH"), calls);
    }

    @Test
    void aRefusalWhileTheFormIsOpenIsShownInTheForm() {
        view.clickNewAccount();
        view.typeNewAccount("coach1", "", "secretpass", "secretpass");

        viewModel.showError("That username is already taken.");

        assertTrue(view.isCreateFormOpen(), "the form stays open so the typing is not lost");
        assertEquals("That username is already taken.", view.createStatus());
        assertEquals(" ", view.status(), "the refusal belongs in the form, not under it");
    }

    @Test
    void aSuccessClearsAndClosesTheCreateForm() {
        view.clickNewAccount();
        view.typeNewAccount("player9", "Pat Nine", "secretpass", "secretpass");
        view.selectNewRole("COACH");

        viewModel.showAccounts(ManageUsersOutputData.of("Account created for player9.",
                List.of(new User("player9", "pw", "Pat Nine", Role.PLAYER))));

        assertFalse(view.isCreateFormOpen());
        assertTrue(view.status().contains("Account created for player9"), view.status());
        view.clickNewAccount();
        view.clickCreate();
        assertEquals(List.of("create:|||PLAYER"), calls,
                "after a success the form should be empty again, on the safe role");
    }

    @Test
    void signingOutClosesTheFormAndDropsWhatWasTyped() {
        session.setCurrentUser(new User("admin1", "pw", "Ada Admin", Role.ADMIN));
        view.clickNewAccount();
        view.typeNewAccount("player9", "Pat Nine", "secretpass", "secretpass");

        session.clearCurrentUser();

        assertFalse(view.isCreateFormOpen());
        view.clickNewAccount();
        view.clickCreate();
        assertEquals("create:|||PLAYER", calls.get(calls.size() - 1),
                "the next administrator must not find the last one's typing");
    }

    // ------------------------------------------------------------------
    // Rows
    // ------------------------------------------------------------------

    @Test
    void eachRowStartsOnItsStoredRoleAndDrawingItSendsNothing() {
        showAccounts(new User("admin1", "pw", "Ada Admin", Role.ADMIN),
                new User("player1", "pw", "Pat Player", Role.PLAYER));

        assertEquals("ADMIN", view.roleShown("admin1"));
        assertEquals("PLAYER", view.roleShown("player1"));
        assertTrue(calls.isEmpty(), "filling the pickers must not change anyone's role");
    }

    @Test
    void saveIsHiddenUntilAPickDiffersFromTheStoredRole() {
        showAccounts(new User("player1", "pw", "Pat Player", Role.PLAYER));

        assertFalse(view.isSaveShown("player1"));
        view.chooseRole("player1", "COACH");
        assertTrue(view.isSaveShown("player1"));
        view.chooseRole("player1", "PLAYER");
        assertFalse(view.isSaveShown("player1"), "picking the stored role again hides Save");
    }

    @Test
    void pickingARoleSendsNothingUntilSaveIsPressed() {
        showAccounts(new User("player1", "pw", "Pat Player", Role.PLAYER),
                new User("coach1", "pw", "Coach One", Role.COACH));

        view.chooseRole("player1", "COACH");
        assertTrue(calls.isEmpty(), "a pick on its own must not re-role anybody");

        view.clickSaveRole("player1");
        assertEquals(List.of("role:player1|COACH"), calls);
    }

    @Test
    void savingTheRoleAnAccountAlreadyHasSendsNothing() {
        showAccounts(new User("player1", "pw", "Pat Player", Role.PLAYER));

        view.chooseRole("player1", "PLAYER");
        view.clickSaveRole("player1");

        assertTrue(calls.isEmpty());
    }

    @Test
    void aRefusedRoleChangePutsThePickerBackOnTheStoredRole() {
        showAccounts(new User("player1", "pw", "Pat Player", Role.PLAYER));
        view.chooseRole("player1", "ADMIN");
        view.clickSaveRole("player1");

        viewModel.showError("There must be at least one active administrator.");

        assertEquals("PLAYER", view.roleShown("player1"),
                "the row must show what is stored, not the refused choice");
        assertFalse(view.isSaveShown("player1"));
        assertEquals("There must be at least one active administrator.", view.status());
    }

    @Test
    void anActiveAccountOffersDeactivate() {
        showAccounts(new User("player1", "pw", "Pat Player", Role.PLAYER));

        assertEquals("Deactivate", view.accountAction("player1"));
        view.clickAccountAction("player1");

        assertEquals(List.of("deactivate:player1"), calls);
    }

    @Test
    void aDeactivatedAccountOffersReactivate() {
        showAccounts(new User("player1", "pw", "Pat Player", Role.PLAYER, false));

        assertEquals("Reactivate", view.accountAction("player1"));
        view.clickAccountAction("player1");

        assertEquals(List.of("reactivate:player1"), calls);
    }

    @Test
    void theSignedInAdministratorsOwnRowHasNoControls() {
        session.setCurrentUser(new User("admin1", "pw", "Ada Admin", Role.ADMIN));
        showAccounts(new User("admin1", "pw", "Ada Admin", Role.ADMIN),
                new User("player1", "pw", "Pat Player", Role.PLAYER));

        assertFalse(view.hasControls("admin1"), "the use cases refuse a self-change anyway");
        assertTrue(view.hasControls("player1"));
    }

    @Test
    void theListShowsEveryAccountWithItsRoleAndStatus() {
        showAccounts(new User("admin1", "pw", "Ada Admin", Role.ADMIN),
                new User("player1", "pw", "Pat Player", Role.PLAYER, false));

        final String listed = view.listedAccounts();

        assertTrue(listed.contains("admin1 - Ada Admin - ADMIN - active"), listed);
        assertTrue(listed.contains("player1 - Pat Player - PLAYER - deactivated"), listed);
    }

    @Test
    void theCountsFollowTheList() {
        showAccounts(new User("admin1", "pw", "Ada Admin", Role.ADMIN),
                new User("admin2", "pw", "Ada Two", Role.ADMIN, false),
                new User("player1", "pw", "Pat Player", Role.PLAYER));

        assertEquals("accounts=3 admins=1 deactivated=1", view.counts(),
                "a deactivated administrator cannot administer, so it is not counted as one");
    }

    @Test
    void aRefusalIsShownAndKeepsTheListVisible() {
        showAccounts(new User("player1", "pw", "Pat Player", Role.PLAYER));

        viewModel.showError("You cannot change your own role.");

        assertEquals("You cannot change your own role.", view.status());
        assertTrue(view.listedAccounts().contains("player1"), "the list should stay on screen");
    }

    private void showAccounts(User... users) {
        viewModel.showAccounts(ManageUsersOutputData.of("Loaded.", List.of(users)));
    }
}
