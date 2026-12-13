---
name: Bug report
about: Sign-in, group sync or settings do not work as documented
title: ''
labels: bug
assignees: ''

---

**Never paste a client secret, a token or a real tenant id. Replace ids with placeholders and strip the Authorization and Cookie headers from anything you attach.**

**Notify authors**
* @lastlink

**Describe the bug**
A clear and concise description of what the bug is.

**To reproduce**
1. Settings under General Settings > Microsoft Entra ID: (which ones are set, without values)
2. Go to the SonarQube login page
3. Click "Log in with Microsoft Entra ID"
4. See the error

**Expected behavior**
What you expected to happen.

**Screenshots**
If applicable. Hide tenant ids, client ids and e-mail addresses.

**Environment**
 - SonarQube version and edition: [e.g. Community Build 26.10]
 - Plugin version (Administration > Marketplace > Installed): 
 - Entra user type: [member / guest, work or personal account]
 - Groups: [Security groups claim configured? `groupMapping` used?]
 - Behind a reverse proxy: [yes/no, and the Server base URL setting]

**Server log**
The lines around the failure from `web.log`, with ids replaced by placeholders.

**Additional context**
Anything else about the problem.
