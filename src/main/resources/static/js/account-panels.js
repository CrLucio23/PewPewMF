(() => {
    const nav = document.querySelector('.panel-nav');
    if (!nav) return;
    const tabs = Array.from(nav.querySelectorAll('a[href^="#"]'));
    const panels = tabs.map(tab => document.getElementById(tab.hash.slice(1)));
    const activate = () => {
        const index = Math.max(0, tabs.findIndex(tab => tab.hash === location.hash));
        tabs.forEach((tab, i) => {
            tab.setAttribute('aria-current', i === index ? 'page' : 'false');
            if (panels[i]) panels[i].hidden = i !== index;
        });
    };
    window.addEventListener('hashchange', activate);
    activate();
    const code = document.getElementById('codice-simulato');
    if (code) {
        const value = window.prompt('Codice di conferma simulato: ' + code.textContent + '\nInseriscilo per confermare la cancellazione.');
        if (value !== null) document.getElementById('codice').value = value;
    }
})();
