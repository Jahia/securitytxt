import {DocumentNode} from 'graphql';
import {createUser, deleteUser, grantRoles, setNodeProperty} from '@jahia/cypress';

describe('Security.txt edit rights', () => {
    const siteKey = 'digitall';
    const nodePath = `/sites/${siteKey}/securitytxt`;
    const editor = {username: 'securitytxt-editor', password: 'Editor-pwd-2026'};
    // eslint-disable-next-line @typescript-eslint/no-var-requires
    const updateSecurityTxt: DocumentNode = require('graphql-tag/loader!../fixtures/graphql/mutation/updateSecurityTxt.graphql');
    // eslint-disable-next-line @typescript-eslint/no-var-requires
    const getSecurityTxtSettings: DocumentNode = require('graphql-tag/loader!../fixtures/graphql/query/getSecurityTxtSettings.graphql');

    const saveContact = (contact: string) => cy.apollo({
        mutation: updateSecurityTxt,
        variables: {
            siteKey,
            contact,
            expires: null,
            acknowledgments: null,
            canonical: null,
            encryption: null,
            hiring: null,
            policy: null,
            preferredLanguages: null
        }
    });

    const storedContact = () => cy.apollo({query: getSecurityTxtSettings, variables: {siteKey}, fetchPolicy: 'no-cache'})
        .its('data.securityTxt.settings.contact');

    before(() => {
        cy.apolloClient();
        createUser(editor.username, editor.password);
        grantRoles(`/sites/${siteKey}`, ['editor'], editor.username, 'USER');
    });

    beforeEach(() => {
        cy.apolloClient();
        saveContact('mailto:team@example.com');
    });

    after(() => {
        cy.apolloClient();
        deleteUser(editor.username);
    });

    it('keeps the saved contact when a site editor changes the node through the content API', () => {
        cy.apolloClient(editor);
        setNodeProperty(nodePath, 'contact', 'mailto:someone@example.org', 'en', {errorPolicy: 'all'})
            .should((result: {errors?: unknown[]}) => {
                expect(result.errors).to.not.be.empty;
            });

        cy.apolloClient();
        storedContact().should('eq', 'mailto:team@example.com');
    });

    it('lets a server administrator change the contact through the content API', () => {
        setNodeProperty(nodePath, 'contact', 'mailto:security-team@example.com', 'en');
        storedContact().should('eq', 'mailto:security-team@example.com');
    });

    it('keeps each contact on a single line', () => {
        setNodeProperty(nodePath, 'contact', 'mailto:team@example.com\nsecond line', 'en', {errorPolicy: 'all'})
            .should((result: {errors?: unknown[]}) => {
                expect(result.errors).to.not.be.empty;
            });
        storedContact().should('eq', 'mailto:team@example.com');
    });
});
