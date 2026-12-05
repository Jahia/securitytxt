package org.jahia.community.securitytxt;

import org.jahia.services.content.JCRNodeWrapper;
import org.jahia.services.content.JCRSessionWrapper;
import org.jahia.services.content.decorator.JCRSiteNode;
import org.jahia.services.content.nodetypes.ExtendedNodeType;
import org.jahia.services.content.nodetypes.ExtendedPropertyDefinition;
import org.junit.Before;
import org.junit.Test;

import javax.jcr.AccessDeniedException;
import javax.jcr.PropertyType;
import javax.jcr.RepositoryException;
import javax.jcr.Value;
import javax.jcr.nodetype.ConstraintViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link SecurityTxtPropertyInterceptor}.
 */
public class SecurityTxtPropertyInterceptorTest {

    private final SecurityTxtPropertyInterceptor interceptor = new SecurityTxtPropertyInterceptor();
    private JCRNodeWrapper node;
    private JCRSessionWrapper session;
    private JCRSiteNode site;
    private ExtendedPropertyDefinition definition;

    @Before
    public void setUp() throws RepositoryException {
        node = mock(JCRNodeWrapper.class);
        session = mock(JCRSessionWrapper.class);
        site = mock(JCRSiteNode.class);
        definition = mock(ExtendedPropertyDefinition.class);
        when(node.getSession()).thenReturn(session);
        when(node.getResolveSite()).thenReturn(site);
    }

    private static Value stringValue(String text) throws RepositoryException {
        final Value value = mock(Value.class);
        when(value.getType()).thenReturn(PropertyType.STRING);
        when(value.getString()).thenReturn(text);
        return value;
    }

    private void declaredBy(String nodeTypeName) {
        final ExtendedNodeType type = mock(ExtendedNodeType.class);
        when(type.getName()).thenReturn(nodeTypeName);
        when(definition.getDeclaringNodeType()).thenReturn(type);
    }

    @Test
    public void appliesToSecurityTxtPropertiesOnly() {
        declaredBy("jnt:securitytxt");
        assertThat(interceptor.canApplyOnProperty(node, definition)).isTrue();

        declaredBy("mix:title");
        assertThat(interceptor.canApplyOnProperty(node, definition)).isFalse();
    }

    @Test
    public void siteSettingsManagerCanEditContact() throws RepositoryException {
        when(site.hasPermission(SecurityTxtPropertyInterceptor.PERMISSION)).thenReturn(true);
        final Value contact = stringValue("mailto:team@example.com");

        assertThat(interceptor.beforeSetValue(node, "contact", definition, contact)).isSameAs(contact);
        assertThatCode(() -> interceptor.beforeRemove(node, "policyUrl", definition)).doesNotThrowAnyException();
    }

    @Test
    public void editingRequiresTheSiteSettingsPermission() throws RepositoryException {
        when(site.hasPermission(SecurityTxtPropertyInterceptor.PERMISSION)).thenReturn(false);
        final Value contact = stringValue("mailto:team@example.com");

        assertThatThrownBy(() -> interceptor.beforeSetValue(node, "contact", definition, contact))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> interceptor.beforeSetValues(node, "contact", definition, new Value[]{contact}))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> interceptor.beforeRemove(node, "contact", definition))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    public void moduleServiceSessionCanEdit() throws RepositoryException {
        when(session.isSystem()).thenReturn(true);
        final Value contact = stringValue("https://example.com/contact");

        assertThat(interceptor.beforeSetValue(node, "contact", definition, contact)).isSameAs(contact);
    }

    @Test
    public void valuesAreSingleLine() throws RepositoryException {
        when(session.isSystem()).thenReturn(true);

        assertThatThrownBy(() -> interceptor.beforeSetValue(node, "contact", definition,
                stringValue("mailto:team@example.com\nsecond line")))
                .isInstanceOf(ConstraintViolationException.class);
        assertThatThrownBy(() -> interceptor.beforeSetValue(node, "preferredLanguages", definition,
                stringValue("en, fr\r")))
                .isInstanceOf(ConstraintViolationException.class);
        assertThat(interceptor.beforeSetValue(node, "preferredLanguages", definition, stringValue("en, fr")))
                .isNotNull();
    }
}
