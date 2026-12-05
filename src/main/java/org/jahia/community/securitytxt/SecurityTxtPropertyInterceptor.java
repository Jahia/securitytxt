package org.jahia.community.securitytxt;

import org.jahia.services.content.JCRNodeWrapper;
import org.jahia.services.content.JCRStoreService;
import org.jahia.services.content.decorator.JCRSiteNode;
import org.jahia.services.content.interceptor.BaseInterceptor;
import org.jahia.services.content.nodetypes.ExtendedNodeType;
import org.jahia.services.content.nodetypes.ExtendedPropertyDefinition;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Deactivate;

import javax.jcr.AccessDeniedException;
import javax.jcr.PropertyType;
import javax.jcr.RepositoryException;
import javax.jcr.Value;
import javax.jcr.nodetype.ConstraintViolationException;

/**
 * Applies the security.txt editing rules to the properties of {@code jnt:securitytxt}, whatever API writes them:
 * the caller needs {@code siteAdminSecurityTxt} on the site, and string values are single-line.
 */
@Component(immediate = true, service = {})
public class SecurityTxtPropertyInterceptor extends BaseInterceptor {

    public static final String NODE_TYPE = "jnt:securitytxt";
    public static final String PERMISSION = "siteAdminSecurityTxt";

    @Activate
    public void activate() {
        JCRStoreService.getInstance().addInterceptor(this);
    }

    @Deactivate
    public void deactivate() {
        JCRStoreService.getInstance().removeInterceptor(this);
    }

    @Override
    public boolean canApplyOnProperty(JCRNodeWrapper node, ExtendedPropertyDefinition definition) {
        final ExtendedNodeType declaringType = definition.getDeclaringNodeType();
        return declaringType != null && NODE_TYPE.equals(declaringType.getName());
    }

    @Override
    public Value beforeSetValue(JCRNodeWrapper node, String name, ExtendedPropertyDefinition definition,
                                Value originalValue) throws RepositoryException {
        checkEditRights(node);
        checkSingleLine(name, originalValue);
        return originalValue;
    }

    @Override
    public Value[] beforeSetValues(JCRNodeWrapper node, String name, ExtendedPropertyDefinition definition,
                                   Value[] originalValues) throws RepositoryException {
        checkEditRights(node);
        if (originalValues != null) {
            for (Value value : originalValues) {
                checkSingleLine(name, value);
            }
        }
        return originalValues;
    }

    @Override
    public void beforeRemove(JCRNodeWrapper node, String name, ExtendedPropertyDefinition definition)
            throws RepositoryException {
        checkEditRights(node);
    }

    static void checkEditRights(JCRNodeWrapper node) throws RepositoryException {
        if (node.getSession().isSystem()) {
            return;
        }
        final JCRSiteNode site = node.getResolveSite();
        final boolean allowed = site != null ? site.hasPermission(PERMISSION) : node.hasPermission(PERMISSION);
        if (!allowed) {
            throw new AccessDeniedException(PERMISSION);
        }
    }

    static void checkSingleLine(String name, Value value) throws RepositoryException {
        if (value == null || value.getType() != PropertyType.STRING) {
            return;
        }
        if (!SecurityTxtFieldValidator.isFreeOfCrlf(value.getString())) {
            throw new ConstraintViolationException("Invalid value for field '" + name + "': must be a single line");
        }
    }
}
