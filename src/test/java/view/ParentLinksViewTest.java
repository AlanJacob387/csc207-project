package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import entity.Role;
import entity.User;
import interface_adapter.Session;
import interface_adapter.link_parent_to_player.LinkParentToPlayerController;
import interface_adapter.link_parent_to_player.LinkParentToPlayerViewModel;
import use_case.link_parent_to_player.LinkParentToPlayerInputData;
import use_case.link_parent_to_player.LinkParentToPlayerOutputData;
import use_case.link_parent_to_player.LinkParentToPlayerOutputData.AccountRow;
import use_case.link_parent_to_player.LinkParentToPlayerOutputData.LinkRow;

class ParentLinksViewTest {
    @Test
    void unlinkRequiresAnExplicitRelationshipAndUsesThatPair() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final Fixture fixture = new Fixture();
            final JButton unlink = named(fixture.view, "parentLinkDelete", JButton.class);
            final JList<?> rows = named(fixture.view, "parentLinkList", JList.class);
            assertFalse(unlink.isEnabled());
            rows.setSelectedIndex(1);
            assertTrue(unlink.isEnabled());
            unlink.doClick(0);
            final LinkParentToPlayerInputData request = fixture.requests.get(fixture.requests.size() - 1);
            assertEquals("unlink", request.action());
            assertEquals("parent2", request.parentUsername());
            assertEquals("player2", request.playerUsername());
            fixture.model.showSuccess(fixture.data);
            assertFalse(unlink.isEnabled());
        });
    }

    @Test
    void failedReadAndSessionChangeClearLinksAndDisableEdits() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final Fixture fixture = new Fixture();
            final JList<?> rows = named(fixture.view, "parentLinkList", JList.class);
            final JButton unlink = named(fixture.view, "parentLinkDelete", JButton.class);
            final JButton link = named(fixture.view, "parentLinkSave", JButton.class);
            assertTrue(link.isEnabled());
            rows.setSelectedIndex(0);
            fixture.model.showError("Unable to load links.");
            assertEquals(0, rows.getModel().getSize());
            assertFalse(link.isEnabled());
            assertFalse(unlink.isEnabled());
            fixture.model.showSuccess(fixture.data);
            assertEquals(2, rows.getModel().getSize());
            fixture.session.clearCurrentUser();
            assertEquals(0, rows.getModel().getSize());
            assertFalse(link.isEnabled());
            assertFalse(unlink.isEnabled());
        });
    }

    private static final class Fixture {
        private final Session session = new Session();
        private final LinkParentToPlayerViewModel model = new LinkParentToPlayerViewModel();
        private final List<LinkParentToPlayerInputData> requests = new ArrayList<>();
        private final LinkParentToPlayerOutputData data = new LinkParentToPlayerOutputData(
                List.of(new AccountRow("parent1", "Parent One"), new AccountRow("parent2", "Parent Two")),
                List.of(new AccountRow("player1", "Player One"), new AccountRow("player2", "Player Two")),
                List.of(new LinkRow("parent1", "Parent One", "player1", "Player One"),
                        new LinkRow("parent2", "Parent Two", "player2", "Player Two")), "");
        private final ParentLinksView view;

        private Fixture() {
            session.setCurrentUser(new User("admin1", "pw", "Admin", Role.ADMIN));
            view = new ParentLinksView(new LinkParentToPlayerController(requests::add), model, session);
            model.showSuccess(data);
        }
    }

    private static <T extends Component> T named(Container root, String name, Class<T> type) {
        for (Component component : root.getComponents()) {
            if (type.isInstance(component) && name.equals(component.getName())) {
                return type.cast(component);
            }
            if (component instanceof Container child) {
                final T match = named(child, name, type);
                if (match != null) {
                    return match;
                }
            }
        }
        return null;
    }
}
