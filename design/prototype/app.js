// Prototype logic, exactly as in the design. Demo data is inside data(). It is a visual reference, not production code:
// the rules are written out in docs/SPEC.md and, in readable form, in reference/board.mjs and reference/position.mjs.
class Component extends DCLogic {
  state = { place: null, sel: undefined, n: 0 };
  componentDidMount() { this.t0 = Date.now(); this.iv = setInterval(() => this.setState((s) => ({ n: s.n + 1 })), 1000); }
  componentWillUnmount() { clearInterval(this.iv); }

  data() {
    if (this._d) return this._d;
    const S = {};
    ('Central 7684 4394|Bahnhofquai/HB 7756 4174|Bahnhofplatz/HB 7724 3934|Bahnhofstrasse/HB 7622 3946|Rennweg 7307 3846|Paradeplatz 6973 3892|Stockerstrasse 6787 3542|Tunnelstrasse 6614 3253|Bahnhof Enge 6413 3157|Museum Rietberg 6072 3156|Brunaustrasse 5613 3222|Billoweg 5147 3197|Bahnhof Wollishofen 4703 3292|Renggerstrasse 4447 3296|Morgental 4395 3014|Butzenstrasse 4141 3031|Wollishoferplatz 3844 3016|Löwenplatz 7590 3742|Sihlpost/HB 7610 3420|Stauffacher 7343 2925|Bezirksgebäude 7417 2556|Kalkbreite 7442 2134|Lochergut 7541 1752|Zypressenstrasse 7669 1377|Albisriederplatz 7821 1040|Altes Krematorium 7781 787|Hubertus 7738 -85|Siemens 7846 -598|Fellenbergstrasse 7572 -1159|Albisrieden 7438 -1522|Rudolf-Brun-Brücke 7395 4293|Rathaus 7174 4288|Helmhaus 7007 4329|Bellevue 6709 4512|Bahnhof Stadelhofen 6635 4813|Kreuzplatz 6488 5408|Signaustrasse 6323 5762|Hegibachplatz 6169 6062|Hedwigsteig 6042 6503|Wetlistrasse 6016 6863|Burgwies 5802 7187|Balgrist 5458 7502|Friedhof Enzenbühl 5097 8028|Rehalp 5103 8298|Sihlquai/HB 7987 3761|Museum für Gestaltung 8212 3494|Limmatplatz 8460 3162|Quellenstrasse 8674 2875|Löwenbräu 8840 2607|Escher-Wyss-Platz 9080 2240|Schiffbau 8803 1987|Technopark 8906 1536|Toni-Areal 9004 1059|Sportweg 9162 586|Aargauerstrasse 9218 249|Würzgraben 9209 -514|Altstetten Nord 9207 -1009|Neumarkt 7277 4735|Kunsthaus 7044 4914|Sprecherstrasse 6749 5226|Freiestrasse 6280 6298|Klusplatz 6404 6650|Kapfstrasse 6115 7120|Schlyfi 6259 7414|Drusbergstrasse 6034 7884|Waserstrasse 5832 8406|Zentrum Witikon 5832 8659|Berghaldenstrasse 5851 9002|Loorenstrasse 5986 9452|Zweiackerstrasse 5705 9788|Kienastenwies 5515 10116|Haldenegg 7965 4451|ETH/Unispital 7729 4823|Platte 7501 5264|Voltastrasse 7687 5452|Kirche Fluntern 7640 5939|Toblerplatz 7909 5935|Zürichbergstrasse 7873 6411|Susenbergstrasse 7854 6801|Zoo 8157 7155|Sonneggstrasse 8284 4369|Ottikerstrasse 8519 4241|Röslistrasse 8866 4050|Schaffhauserplatz 9163 3871|Guggachstrasse 9571 4014|Milchbuck 9779 4178|Tierspital 10190 5180|Waldgarten 10372 5720|Ueberlandpark 10594 6387|Schwamendingerplatz 10459 7190|Roswiesen 10295 7698|Glattwiesen 10160 8176|Probstei 10022 8659|Mattenhof 9864 9092|Stettbach 9727 9613|Opernhaus 6541 4765|Kreuzstrasse 6319 4980|Feldeggstrasse 6051 5206|Höschgasse 5800 5421|Fröhlichstrasse 5517 5690|Wildbachstrasse 5319 5887|Tiefenbrunnen 5042 6099|Kanonengasse 7847 3030|Militär-/Langstrasse 7960 2763|Bäckeranlage 7867 2311|Güterbahnhof 8031 1997|Hardplatz 8234 1453|Herdernstrasse 8483 917|SBB-Werkstätte 8656 337|Letzipark 8777 -79|Letzibach 8908 -531|Bahnhof Altstetten 9111 -1162|Seidelhof 9192 -1628|Farbhof 9113 -2083|Micafil 9304 -2548|Hermetschloo 9415 -2611|Haldenbach 8029 4838|Winkelriedstrasse 8319 4822|Seilbahn Rigiblick 8591 4837|Kinkelstrasse 8889 4634|Letzistrasse 9068 4549|Langmauerstrasse 9354 4478|Universität Irchel 9616 4483|Hirschwiesenstrasse 10027 4351|Berninaplatz 10364 4791|Salersteig 10608 4848|Sternen Oerlikon 11007 4623|Oerlikon Ost 11334 4584|Leutschenbach 11464 5131|Oerlikerhus 11759 5421|Glattpark 12038 5677|Lindberghplatz 12560 6107|Glattbrugg 13057 5936|Bäuler 13554 5791|Unterriet 13763 6183|Balsberg 14161 6861|Flughafen Bahnhof 15016 6375|Flughafen 15216 7173|Bucheggplatz 9841 3329|Laubiweg 9499 3634|Hottingerplatz 6947 5441|Römerhof 6809 6028|Hölderlinstrasse 6611 6240|Bürkliplatz 6654 4079|Kantonalbank 6817 3974|Sihlstrasse 7227 3457|Letzigrund 8124 373|Freihofstrasse 8323 -63|Kappeli 8499 -461|Grimselstrasse 8697 -991|Lindenplatz 8782 -1389|Bachmattstrasse 8892 -1695|Mülligen 9564 -3271|Gasometerbrücke 9761 -3940|Wagonsfabrik 9851 -4582|Schlieren Zentrum 9782 -5157|Schlieren Geissweid 9782 -5576|Rentenanstalt 6339 3504|Schweizer Rück 5988 3551|Sukkulentensammlung 5493 3430|Landiwiese 5098 3423|Wollishofen Werft 4759 3435|Rote Fabrik 4273 3602|Seerose 3891 3814|Stadtgrenze 3504 4147|Weinbergstrasse 3199 4328|Paradiessteig 2969 4315|Sanatorium 2711 4445|Gemeindehaus 2506 4526|Schwelle 2168 4523|Auf Brunnen 1877 4575|Kilchberg Kirche 1777 4151|Neuweid 1683 3909|Paradiesstrasse 2873 4722|Bendlikon 2209 5061|Lindt & Sprüngli 1907 5113|Englischviertelstrasse 6673 5817|Waffenplatzstrasse 6148 2575|Enge Bederstrasse 6456 3046|Sihlcity Nord 6006 2303|Saalsporthalle 5786 2040|Laubegg 5873 1709|Uetlihof 5674 1396|Strassenverkehrsamt 5315 1132|Albisgütli 5200 771|Bahnhof Selnau 7067 3201|Helvetiaplatz 7636 2536|Bahnhof Hardbrücke 8520 1711|Förrlibuckstrasse 9221 1715|Fischerweg 9357 1212|Bernoulli-Häuser 9377 871|Hardturm 9417 450|Hardhof 9635 -253|Tüffenwies 9792 -528|Grünaustrasse 9523 -1079|Bändliweg 9636 -1499|Werdhölzli 9783 -1798|Kantonsschule 7272 5052|Werd 7232 2685|Bahnhof Wiedikon 7143 2419|Schmiede Wiedikon 7015 1926|Goldbrunnenplatz 7029 1392|Talwiesenstrasse 6995 965|Heuried 6941 635|Schaufelbergerstrasse 6891 185|Triemliplatz 6815 -462|Heerenwiesen 10472 7632|Luegisland 10601 8139|Luchswiesen 10687 8587|Altried 10563 9100|Hirzenbach 10325 9116|Stampfenbachplatz 8029 4278|Beckenhof 8408 4045|Kronenstrasse 8826 3921|Brunnenhof 10198 3519|Bad Allenmoos 10590 3779|Regensbergbrücke 10883 3928|Bahnhof Oerlikon 11149 4479|Messe/Hallenstadion 11096 5009|Fernsehstudio 11818 6174|Auzelg 11709 6884|Felsenrainstrasse 11679 4530|Seebacherplatz 11987 4837|Seebach 12186 4978|Wipkingerplatz 9259 2358|Waidfussweg 9550 1840|Eschergutweg 9627 1204|Alte Trotte 9760 766|Schwert 9973 462|Meierhofplatz 10201 -63|Zwielplatz 10219 -320|Wartau 10277 -837|Winzerstrasse 10377 -1362|Frankental 10547 -1837|Nordstrasse 8833 3616|Lettenstrasse 9057 3274|Bahnhof Wipkingen 9344 2952|Rosengartenstrasse 9433 2546|Lehenstrasse 9614 2072|Rebbergsteig 9690 1497|Kempfhofsteig 9730 1003|Wieslergasse 10407 -404|Singlistrasse 10511 -651|Segantinistrasse 10745 -1003|Giblenstrasse 11073 -1405|Heizenholz 11230 -1610|Geeringstrasse 11444 -1956|Rütihof 11345 -2269|Scheuchzerstrasse 8779 4424|Rotbuchstrasse 9128 3612|Nürenbergstrasse 9226 3344|Sackzelg 7439 -449|Schulhaus Altweg 7228 -580|In der Ey 6924 -838|Vogelsangstrasse 8354 4907|Spyriplatz 8228 5198|Bethanien 8091 5600|Hofstrasse 7336 6156|Klosbach 7003 6415|Hölderlinsteig 6700 6504|Goldauerstrasse 8621 5016|Hadlaubstrasse 8680 5133|Germaniastrasse 8730 5253|Rigiblick 8733 5342|Polybahn 7654 4404|Polyterrasse 7686 4640|Bürkliplatz pier 6566 4100|~1 6000 4290|~2 4500 4600|~3 3000 5000|Kilchberg pier 2255 5178|~4 1000 6500|Horgen -3811 9752')
      .split('|').forEach((x) => { const p = x.split(' '); const b = +p.pop(), a = +p.pop(); S[p.join(' ')] = [b * 0.7528, -a * 1.112]; });
    const R = {
      2: 'Schlieren Geissweid,Schlieren Zentrum,Wagonsfabrik,Gasometerbrücke,Mülligen,Micafil,Farbhof,Bachmattstrasse,Lindenplatz,Grimselstrasse,Kappeli,Freihofstrasse,Letzigrund,Albisriederplatz,Zypressenstrasse,Lochergut,Kalkbreite,Bezirksgebäude,Stauffacher,Sihlstrasse,Paradeplatz,Kantonalbank,Bürkliplatz,Bellevue,Bahnhof Stadelhofen,Kreuzplatz,Englischviertelstrasse,Römerhof,Hölderlinstrasse,Klusplatz',
      3: 'Albisrieden,Fellenbergstrasse,Siemens,Hubertus,Altes Krematorium,Albisriederplatz,Zypressenstrasse,Lochergut,Kalkbreite,Bezirksgebäude,Stauffacher,Sihlpost/HB,Löwenplatz,Bahnhofplatz/HB,Central,Neumarkt,Kunsthaus,Hottingerplatz,Römerhof,Hölderlinstrasse,Klusplatz',
      4: 'Altstetten Nord,Würzgraben,Aargauerstrasse,Sportweg,Toni-Areal,Technopark,Schiffbau,Escher-Wyss-Platz,Löwenbräu,Quellenstrasse,Limmatplatz,Museum für Gestaltung,Sihlquai/HB,Bahnhofquai/HB,Central,Rudolf-Brun-Brücke,Rathaus,Helmhaus,Bellevue,Bahnhof Stadelhofen,Kreuzplatz,Signaustrasse,Hegibachplatz,Hedwigsteig,Wetlistrasse,Burgwies,Balgrist,Friedhof Enzenbühl,Rehalp',
      5: 'Laubegg,Saalsporthalle,Sihlcity Nord,Waffenplatzstrasse,Enge Bederstrasse,Tunnelstrasse,Stockerstrasse,Paradeplatz,Kantonalbank,Bürkliplatz,Bellevue,Bahnhof Stadelhofen',
      6: 'Bahnhofplatz/HB,Central,Haldenegg,ETH/Unispital,Platte,Voltastrasse,Kirche Fluntern,Toblerplatz,Zürichbergstrasse,Susenbergstrasse,Zoo',
      7: 'Wollishoferplatz,Butzenstrasse,Morgental,Renggerstrasse,Bahnhof Wollishofen,Billoweg,Brunaustrasse,Museum Rietberg,Bahnhof Enge,Tunnelstrasse,Stockerstrasse,Paradeplatz,Rennweg,Bahnhofstrasse/HB,Central,Haldenegg,Sonneggstrasse,Ottikerstrasse,Röslistrasse,Schaffhauserplatz,Guggachstrasse,Milchbuck,Tierspital,Waldgarten,Ueberlandpark,Schwamendingerplatz,Roswiesen,Glattwiesen,Probstei,Mattenhof,Stettbach',
      8: 'Hardturm,Bernoulli-Häuser,Fischerweg,Förrlibuckstrasse,Escher-Wyss-Platz,Schiffbau,Bahnhof Hardbrücke,Hardplatz,Güterbahnhof,Bäckeranlage,Helvetiaplatz,Stauffacher,Bahnhof Selnau,Tunnelstrasse,Bahnhof Enge,Rentenanstalt,Bürkliplatz,Bellevue,Kunsthaus,Kantonsschule,Platte,Voltastrasse,Kirche Fluntern',
      9: 'Heuried,Talwiesenstrasse,Goldbrunnenplatz,Schmiede Wiedikon,Bahnhof Wiedikon,Werd,Stauffacher,Sihlstrasse,Paradeplatz,Kantonalbank,Bürkliplatz,Bellevue,Kunsthaus,Kantonsschule,ETH/Unispital,Haldenbach,Winkelriedstrasse,Seilbahn Rigiblick,Kinkelstrasse,Letzistrasse,Langmauerstrasse,Universität Irchel,Milchbuck,Tierspital,Waldgarten,Ueberlandpark,Schwamendingerplatz,Heerenwiesen,Luegisland,Luchswiesen,Altried,Hirzenbach',
      10: 'Bahnhofplatz/HB,Central,Haldenegg,ETH/Unispital,Haldenbach,Winkelriedstrasse,Seilbahn Rigiblick,Kinkelstrasse,Letzistrasse,Langmauerstrasse,Universität Irchel,Milchbuck,Hirschwiesenstrasse,Berninaplatz,Salersteig,Sternen Oerlikon,Oerlikon Ost,Leutschenbach,Oerlikerhus,Glattpark,Lindberghplatz,Glattbrugg,Bäuler,Unterriet,Balsberg,Flughafen Bahnhof,Flughafen',
      11: 'Auzelg,Fernsehstudio,Glattpark,Oerlikerhus,Leutschenbach,Messe/Hallenstadion,Sternen Oerlikon,Bahnhof Oerlikon,Regensbergbrücke,Bad Allenmoos,Brunnenhof,Bucheggplatz,Laubiweg,Schaffhauserplatz,Kronenstrasse,Beckenhof,Stampfenbachplatz,Bahnhofquai/HB,Bahnhofstrasse/HB,Rennweg,Paradeplatz,Kantonalbank,Bürkliplatz,Bellevue,Opernhaus,Kreuzstrasse,Feldeggstrasse,Höschgasse,Fröhlichstrasse,Wildbachstrasse,Tiefenbrunnen',
      13: 'Frankental,Winzerstrasse,Wartau,Zwielplatz,Meierhofplatz,Schwert,Alte Trotte,Eschergutweg,Waidfussweg,Wipkingerplatz,Escher-Wyss-Platz,Löwenbräu,Quellenstrasse,Limmatplatz,Museum für Gestaltung,Sihlquai/HB,Bahnhofquai/HB,Bahnhofstrasse/HB,Rennweg,Paradeplatz,Stockerstrasse,Tunnelstrasse,Enge Bederstrasse,Waffenplatzstrasse,Sihlcity Nord,Saalsporthalle,Laubegg,Uetlihof,Strassenverkehrsamt,Albisgütli',
      14: 'Triemliplatz,Schaufelbergerstrasse,Heuried,Talwiesenstrasse,Goldbrunnenplatz,Schmiede Wiedikon,Bahnhof Wiedikon,Werd,Stauffacher,Sihlpost/HB,Löwenplatz,Bahnhofplatz/HB,Bahnhofquai/HB,Stampfenbachplatz,Beckenhof,Kronenstrasse,Schaffhauserplatz,Guggachstrasse,Milchbuck,Hirschwiesenstrasse,Berninaplatz,Salersteig,Sternen Oerlikon,Oerlikon Ost,Felsenrainstrasse,Seebacherplatz,Seebach',
      15: 'Bucheggplatz,Laubiweg,Schaffhauserplatz,Röslistrasse,Ottikerstrasse,Sonneggstrasse,Haldenegg,Central,Rudolf-Brun-Brücke,Rathaus,Helmhaus,Bellevue,Opernhaus,Kreuzstrasse,Feldeggstrasse,Höschgasse,Fröhlichstrasse,Wildbachstrasse,Tiefenbrunnen',
      17: 'Werdhölzli,Bändliweg,Grünaustrasse,Tüffenwies,Hardhof,Hardturm,Bernoulli-Häuser,Fischerweg,Förrlibuckstrasse,Escher-Wyss-Platz,Löwenbräu,Quellenstrasse,Limmatplatz,Museum für Gestaltung,Sihlquai/HB,Bahnhofquai/HB,Bahnhofplatz/HB',
      31: 'Hermetschloo,Micafil,Farbhof,Seidelhof,Bahnhof Altstetten,Letzibach,Letzipark,SBB-Werkstätte,Herdernstrasse,Hardplatz,Güterbahnhof,Bäckeranlage,Militär-/Langstrasse,Kanonengasse,Sihlpost/HB,Löwenplatz,Bahnhofplatz/HB,Central,Neumarkt,Kunsthaus,Sprecherstrasse,Kreuzplatz,Signaustrasse,Hegibachplatz,Freiestrasse,Klusplatz,Kapfstrasse,Schlyfi,Drusbergstrasse,Waserstrasse,Zentrum Witikon,Berghaldenstrasse,Loorenstrasse,Zweiackerstrasse,Kienastenwies',
      33: 'Triemliplatz,In der Ey,Schulhaus Altweg,Sackzelg,Hubertus,Altes Krematorium,Albisriederplatz,Hardplatz,Bahnhof Hardbrücke,Schiffbau,Escher-Wyss-Platz,Rosengartenstrasse,Bahnhof Wipkingen,Nürenbergstrasse,Rotbuchstrasse,Schaffhauserplatz,Scheuchzerstrasse,Seilbahn Rigiblick,Vogelsangstrasse,Spyriplatz,Bethanien,Toblerplatz,Kirche Fluntern,Hofstrasse,Klosbach,Hölderlinsteig,Klusplatz,Freiestrasse,Hegibachplatz',
      46: 'Rütihof,Geeringstrasse,Heizenholz,Giblenstrasse,Segantinistrasse,Singlistrasse,Wieslergasse,Meierhofplatz,Schwert,Kempfhofsteig,Rebbergsteig,Lehenstrasse,Rosengartenstrasse,Bahnhof Wipkingen,Lettenstrasse,Nordstrasse,Stampfenbachplatz,Central,Bahnhofquai/HB',
      161: 'Bürkliplatz,Rentenanstalt,Schweizer Rück,Sukkulentensammlung,Landiwiese,Wollishofen Werft,Rote Fabrik,Seerose,Stadtgrenze,Weinbergstrasse,Paradiessteig,Sanatorium,Gemeindehaus,Schwelle,Auf Brunnen,Kilchberg Kirche,Neuweid',
      165: 'Bürkliplatz,Rentenanstalt,Schweizer Rück,Sukkulentensammlung,Landiwiese,Wollishofen Werft,Rote Fabrik,Seerose,Stadtgrenze,Paradiesstrasse,Bendlikon,Lindt & Sprüngli',
      23: 'Seilbahn Rigiblick,Goldauerstrasse,Hadlaubstrasse,Germaniastrasse,Rigiblick',
      24: 'Polybahn,Polyterrasse',
      B1: 'Bürkliplatz pier,~1,~2,~3,Kilchberg pier', B2: 'Bürkliplatz pier,~1,~2,~3,~4,Horgen'
    };
    Object.keys(R).forEach((k) => { R[k] = R[k].split(','); });
    const w = '#fff', k = '#0C1A30';
    const C = { 2: ['#DE141C', w], 3: ['#00853A', w], 4: ['#49479D', w], 5: ['#8A5A30', w], 6: ['#D99F4F', k], 7: ['#1D1D20', w], 8: ['#A6CE39', k], 9: ['#49479D', w], 10: ['#DB1C7A', w], 11: ['#00853A', w], 13: ['#FFD503', k], 14: ['#007AB8', w], 15: ['#DE141C', w], 17: ['#9E1762', w], 31: ['#9FA3CD', k], 33: ['#E9E6A5', k], 46: ['#C5DFA5', k], 161: ['#82BFE7', k], 165: ['#82BFE7', k], 23: ['#5A6473', w], 24: ['#5A6473', w], B1: ['#0A5C9E', w], B2: ['#0A5C9E', w] };
    const c = (to, dir, ...l) => ({ to, dir, l });
    const P = {
      lake: { name: 'Stadthausquai', me: [6710, 4180], cols: 2, stops: [
        { name: 'Bürkliplatz', key: 'Bürkliplatz', walk: 2, cells: [
          c('Schlieren Geissweid', '<', ['2', '-2+1 6 13 21 28 36 43', 7.5]), c('Klusplatz', '>', ['2', '0+1 8 15 30 38 45 53', 7.5]),
          c('Laubegg', '<', ['5', '0 8 23 30 38 45', 7.5]), c('Bahnhof Stadelhofen', '>', ['5', '14 21 29 36 51', 7.5]),
          c('Hardturm', '<', ['8', '7 15 22 30 37 45 52', 7.5]), c('Kirche Fluntern', '>', ['8', '2 9 17 24 32 39 47', 7.5]),
          c('Heuried', '<', ['9', '2 9+1 24 32 39 47 54', 7.5]), c('Hirzenbach', '>', ['9', '5 12 20 27 35 42', 7.5]),
          c('Auzelg', '<', ['11', '5 12 20 27 35 42 50', 7.5]), c('Tiefenbrunnen', '>', ['11', '1+2 9 16 24 31 39 46 54', 7.5]),
          c('Kilchberg Neuweid', '>', ['161', '29 59', 30]), c('Kilchberg Lindt & Sprüngli', '>', ['165', '6 21 36 51', 15])] },
        { name: 'Bürkliplatz pier', key: 'Bürkliplatz pier', walk: 3, cells: [c('Kilchberg round trip', '>', ['B1', '30 90 150 270', 60]), c('Horgen', '>', ['B2', '80', 1440])] },
        { name: 'Kantonalbank', key: 'Kantonalbank', walk: 4, cells: [], also: [['2', '5', '9', '11'], 'Same trams, closer at Bürkliplatz'] }] },
      central: { name: 'Zähringerplatz', me: [7600, 4520], cols: 2, stops: [
        { name: 'Polybahn', key: 'Polybahn', walk: 2, cells: [c('Polyterrasse (ETH)', '>', ['24', '0 5 10 15 20 25 30', 5])] },
        { name: 'Central', key: 'Central', walk: 3, cells: [
          c('Albisrieden', '<', ['3', '-1 7 14 22 29 37', 7.5]), c('Klusplatz', '>', ['3', '4+1 12 19 27 34', 7.5]),
          c('Altstetten Nord', '<', ['4', '-1+1 7 14 22 29 37', 7.5]), c('Rehalp', '>', ['4', '-1+1 7 14 22 29 37', 7.5]),
          c('Zoo', '>', ['6', '7 22 37', 15]), c('Flughafen', '>', ['10', '3 11 18 26 33', 7.5]),
          c('Wollishoferplatz', '<', ['7', '5 13 20 35', 7.5]), c('Stettbach', '>', ['7', '1 8 16 23', 7.5]),
          c('Bucheggplatz', '<', ['15', '4 19 26 34', 7.5]), c('Tiefenbrunnen', '>', ['15', '2 10 17 25 32', 7.5]),
          c('Hermetschloo', '<', ['31', '2+2 17 25 32', 7.5]), c('Kienastenwies', '>', ['31', '6+2 14 21 29 36', 7.5]),
          c('Bahnhofplatz/HB', '<', ['10', '3+1 11+1 18 26 33', 7.5], ['6', '9 24 32', 7.5]), c('Bahnhofquai/HB', '>', ['46', '4 12 19 27 34', 7.5])] },
        { name: 'Bahnhofquai/HB', key: 'Bahnhofquai/HB', walk: 6, cells: [
          c('Auzelg', '<', ['11', '6 13 21 28 36 43', 7.5]), c('Tiefenbrunnen', '>', ['11', '8 15 23 30 38 45', 7.5]),
          c('Frankental', '<', ['13', '5 12+1 20 27 35 42', 7.5]), c('Albisgütli', '>', ['13', '2 10 17 32 40 47', 7.5]),
          c('Triemliplatz', '<', ['14', '4 12 19 27 34 42', 7.5]), c('Seebach', '>', ['14', '2 10 17 25 32 40 47', 7.5]),
          c('Werdhölzli', '<', ['17', '7 14 22 29 37 44', 7.5]), c('Bahnhofplatz/HB', '>', ['17', '7+1 15 22 30 45', 7.5]),
          c('Rütihof', '<', ['46', '1 8 16 23 31 38 46', 7.5])], also: [['4'], 'closer at Central'] }] },
      hill: { name: 'Rigistrasse', me: [8680, 4980], cols: 1, stops: [
        { name: 'Goldauerstrasse', key: 'Goldauerstrasse', walk: 2, cells: [c('Rigiblick', '>', ['23', '1 7 13 19 25', 6]), c('Seilbahn Rigiblick', '<', ['23', '3 9 15 21 27', 6])] },
        { name: 'Hadlaubstrasse', key: 'Hadlaubstrasse', walk: 2, cells: [], also: [['23'], 'Same funicular, closer at Goldauerstrasse'] },
        { name: 'Seilbahn Rigiblick', key: 'Seilbahn Rigiblick', walk: 3, cells: [
          c('Heuried', '<', ['9', '-2+1 13 21 28', 7.5]), c('Hirzenbach', '>', ['9', '1 8 16 23', 7.5]),
          c('Bahnhofplatz/HB', '<', ['10', '3+2 11 18+1 26', 7.5]), c('Flughafen', '>', ['10', '3 10 18 25', 7.5]),
          c('Triemliplatz', '<', ['33', '4+2 12 19', 7.5]), c('Hegibachplatz', '>', ['33', '6 13+1 21', 7.5])] }] }
    };
    return (this._d = { S, R, C, P });
  }

  mode(l) { return l[0] === 'B' ? 'boat' : +l === 23 || +l === 24 ? 'fun' : +l > 20 ? 'bus' : 'tram'; }

  plate(l, z, h) {
    const [bg, fg] = this.data().C[l], md = this.mode(l), H = h || z;
    const r = md === 'bus' ? H / 2 : Math.max(3, Math.round(z * 0.17));
    let css = `display:inline-flex;align-items:center;justify-content:center;flex:none;box-sizing:border-box;width:${z}px;height:${H}px;border-radius:${r}px;background:${bg};color:${fg};font-weight:700;letter-spacing:-.02em;line-height:1;font-size:${Math.round(Math.min(H * 0.74, z * 0.6) * (l.length > 2 && md !== 'boat' ? 0.76 : 1))}px;font-stretch:${l.length > 2 ? '80%' : '95%'};`;
    if (md === 'fun') css += 'border-radius:0;clip-path:polygon(20% 0,100% 0,80% 100%,0 100%);';
    else if (md === 'boat') css += `border-radius:${r}px ${r}px ${z * 0.42}px ${z * 0.42}px;`;
    else css += 'box-shadow:inset 0 0 0 1px var(--ring);';
    return { css, txt: md === 'boat' ? '' : l, boat: md === 'boat' };
  }

  deps(cell, now) {
    const out = [];
    cell.l.forEach(([line, str, hw]) => {
      const a = str.split(' ').map((x) => { const p = x.split('+'); return [+p[0], +(p[1] || 0)]; });
      let m = a[a.length - 1][0];
      while (m * 60 < now + 5400 && a.length < 90) { m += hw; a.push([Math.round(m), 0]); }
      a.forEach(([mm, d]) => { const T = (mm + d) * 60 - now; if (T > 0) out.push({ line, m: mm, d, T, key: line + '@' + mm }); });
    });
    return out.sort((x, y) => x.T - y.T);
  }

  hhmm(min) { const t = 600 + min; return String(Math.floor(t / 60) % 24).padStart(2, '0') + ':' + String(Math.floor(t) % 60).padStart(2, '0'); }

  renderVals() {
    const D = this.data(), P = this.props, st = this.state;
    const pk = st.place ?? P.place ?? 'lake', place = D.P[pk] || D.P.lake, pace = +(P.pace ?? 1) || 1;
    const now = 150 + (this.t0 ? (Date.now() - this.t0) / 1000 : 0);
    const two = place.cols === 2;
    const wk = (s) => Math.max(1, Math.round(s.walk * pace));
    const rows = place.stops.reduce((n, s) => n + (two ? Math.ceil(s.cells.length / 2) : s.cells.length), 0);
    const strips = place.stops.filter((s) => s.also && !(two && s.cells.length % 2)).length;
    const rowH = Math.min(two ? 80 : 66, Math.floor((710 - 99 - strips * 42) / rows));
    const dense = rowH < 56;
    const fz = two ? (dense ? { to: 13.5, sub: 13, big: 26, pl: 28, gap: 7, wrap: 'nowrap', wi: 12, wh: 15 } : { to: 15, sub: 14.5, big: 32, pl: 36, gap: 8, wrap: 'normal', wi: 14, wh: 17 }) : { to: 19, sub: 15.5, big: 38, pl: 38, gap: 10, wrap: 'nowrap', wi: 16, wh: 20 };
    const lab = (T, m, d) => (T >= 3600 ? this.hhmm(m + d) : String(Math.floor(T / 60)));
    const nm = (l) => ({ tram: 'Tram', bus: 'Bus', fun: 'Funicular', boat: 'Boat' }[this.mode(l)]);
    const flat = [];
    const stops = place.stops.map((s, si) => {
      const walk = wk(s);
      const cells = s.cells.map((c, ci) => {
        const all = this.deps(c, now), soon = all.filter((d) => d.T < walk * 60), ok = all.filter((d) => d.T >= walk * 60);
        const n = ok[0] || all[0], multi = c.l.length > 1, id = si + '.' + ci;
        flat.push({ id, c, s, walk, all, ok, n });
        const order = multi ? [n.line, ...c.l.map((x) => x[0]).filter((x) => x !== n.line)] : [c.l[0][0]];
        const g = soon[soon.length - 1];
        const mini = (d) => (multi ? this.plate(d.line, 17, 14).css : '');
        const sub = (g ? [{ k: 'gh', t: g.T < 60 ? 'now' : lab(g.T, g.m, g.d), d: '', css: '' }] : []).concat(ok.slice(1, 3).filter((d) => d.T < 36000).map((d) => ({ k: 'fo', t: lab(d.T, d.m, d.d), d: d.d && d.T < 3600 ? '+' + d.d : '', css: d.T >= 3600 && two ? 'font-stretch:70%;letter-spacing:-.02em' : '' })));
        const go = n.T - walk * 60 < 60, long = Math.max(...(fz.wrap === 'normal' ? c.to.split(' ') : [c.to]).map((x) => x.length));
        const clock = n.T >= 3600, dg = lab(n.T, n.m, n.d).length;
        const right = clock ? fz.big * 1.85 : (dg * 0.58 + 0.27) * fz.big + (go ? fz.wi + 14 : 0) + (n.d ? 20 : 0);
        const fit = Math.max(62, Math.min(92, Math.floor(((185 - 38 - fz.pl - right) / (long * fz.to * 0.575)) * 25) * 4));
        return {
          open: () => this.setState({ sel: { id, key: n.key } }), to: c.to, sub,
          span: two && ci === s.cells.length - 1 && ci % 2 === 0 && !s.also ? '1 / -1' : 'auto',
          plates: order.map((l) => this.plate(l, fz.pl, multi ? Math.floor(fz.pl * 0.64) : 0)),
          fs: two ? fit + '%' : '100%',
          late: n.d ? '+' + n.d : '', goCls: go ? 'go' : '', goPad: go ? '4px 6px 4px 5px' : '4px 0',
          big: { t: lab(n.T, n.m, n.d), u: !clock, z: clock ? Math.round(fz.big * 0.68) : fz.big },
          aria: `${nm(n.line)} ${this.mode(n.line) === 'boat' ? '' : n.line} to ${c.to}, ${clock ? 'at ' + this.hhmm(n.m + n.d) : 'in ' + Math.floor(n.T / 60) + ' minutes'}${n.d ? ', ' + n.d + ' minutes late' : ''}${go ? ', leave now' : ''}`
        };
      });
      const half = two && s.cells.length % 2;
      const note = s.also ? { span: half ? 'auto' : '1 / -1', text: s.also[1], plates: s.also[0].map((l) => this.plate(l, 22)) } : null;
      return { name: s.name, walk, cells, note };
    });
    const ids = Object.keys(D.P);
    const base = {
      theme: P.theme ?? 'light', stops, rowH, fz, cols: two ? 'repeat(2, minmax(0, 1fr))' : 'minmax(0, 1fr)',
      placeName: place.name, placeAria: `Near ${place.name}. Change place`, clock: this.hhmm(now / 60),
      nextPlace: () => this.setState({ place: ids[(ids.indexOf(pk) + 1) % ids.length], sel: null }),
      close: () => this.setState({ sel: null }), open: false, v: { plate: {}, gi: {}, next: [] }, m: { me: {}, vr: {}, dots: [], labels: [] }, r: { ticks: [] }
    };
    let sel = st.sel;
    if (sel === undefined && P.open) { const [l, to, soon] = P.open.split('>'); const f = flat.find((x) => x.c.to === to && x.c.l.some((y) => y[0] === l)); if (f) { const h = (soon ? f.all : f.ok).find((d) => d.line === l) || f.n; sel = { id: f.id, key: h.key }; } }
    if (!sel) return base;
    const f = flat.find((x) => x.id === sel.id); if (!f) return base;
    return Object.assign(base, { open: true }, this.card(f, f.all.find((d) => d.key === sel.key) || f.n, place, now, nm, lab));
  }

  card(f, d, place, now, nm, lab) {
    const D = this.data(), { c, s, walk } = f, line = d.line, md = this.mode(line), [col, fg] = D.C[line];
    const rgb = [1, 3, 5].map((i) => parseInt(col.slice(i, i + 2), 16)), lum = (rgb[0] * 0.3 + rgb[1] * 0.59 + rgb[2] * 0.11) / 255, night = (this.props.theme ?? 'light') === 'dark';
    const mix = lum < 0.15 ? 0.72 : lum < 0.45 ? 0.38 : 0, ln = night && mix ? 'rgb(' + rgb.map((x) => Math.round(x + (255 - x) * mix)).join(',') + ')' : col, pale = !night && lum > 0.6;
    const names = c.dir === '<' ? D.R[line].slice().reverse() : D.R[line], at = names.indexOf(s.key), xy = (n) => D.S[n];
    const up = names.slice(0, at + 1).reverse(), cum = [0], sp = { tram: 5, bus: 5, fun: 2.2, boat: 3 }[md];
    for (let i = 1; i < up.length; i++) { const a = xy(up[i - 1]), b = xy(up[i]); cum.push(cum[i - 1] + Math.hypot(a[0] - b[0], a[1] - b[1]) / sp + 20); }
    const T = d.T, tot = cum[cum.length - 1], plain = (n) => n.replace(/ pier$/, '');
    let pos, where, j = 0, away = 0;
    if (up.length === 1) { pos = xy(up[0]); where = md === 'boat' ? 'Starts here at the pier' : 'Starts here, not in service yet'; }
    else if (T >= tot) { j = up.length - 1; pos = xy(up[j]); away = j; const q = Math.floor((T - tot) / 60); where = `Waiting at ${up[j]}` + (q > 0 ? `, leaves in ${q} min` : ', about to leave'); }
    else {
      while (cum[j + 1] <= T) j++;
      const a = xy(up[j]), b = xy(up[j + 1]), len = cum[j + 1] - cum[j] - 20, q = Math.max(0, Math.min(1, (T - cum[j] - (j ? 20 : 15)) / len));
      pos = [a[0] + (b[0] - a[0]) * q, a[1] + (b[1] - a[1]) * q]; away = j;
      where = q === 0 ? (j ? `At ${up[j]}` : 'At your stop') : q === 1 ? `Leaving ${up[j + 1]}` : `Between ${up[j + 1]} and ${up[j]}`;
    }
    const W = 366, H = 226, me = [place.me[1] * 0.7528, -place.me[0] * 1.112], stop = xy(s.key);
    const pts = [pos, stop, me], x0 = Math.min(...pts.map((p) => p[0])), x1 = Math.max(...pts.map((p) => p[0])), y0 = Math.min(...pts.map((p) => p[1])), y1 = Math.max(...pts.map((p) => p[1]));
    const k = Math.min(0.3, (W - 110) / (x1 - x0 || 1), (H - 84) / (y1 - y0 || 1)), cx = (x0 + x1) / 2, cy = (y0 + y1) / 2;
    const pr = (p) => [Math.round((W / 2 + (p[0] - cx) * k) * 10) / 10, Math.round((H / 2 + (p[1] - cy) * k) * 10) / 10];
    const path = (a) => a.map((p, i) => (i ? 'L' : 'M') + pr(p).join(' ')).join('');
    const geo = (str) => str.split(' ').map((x) => { const [a, b] = x.split(','); return [b * 0.7528, -a * 1.112]; });
    const lake = geo('6668,4180 6550,4060 6430,3790 6270,3690 6000,3665 5700,3630 5450,3590 5200,3620 4900,3620 4650,3620 4300,3690 3900,3950 3500,4250 3200,4550 2900,4850 2400,5140 1900,5270 1000,5600 0,6400 -2000,8500 -3800,9850 -4500,13000 -3000,14000 -1500,12000 500,9000 1800,8000 4000,6900 5000,5970 5230,5230 5550,5180 5900,4980 6200,4780 6500,4590 6668,4450');
    const limmat = geo('6600,4310 6970,4270 7160,4235 7380,4230 7660,4295 7850,4200 8150,3950 8500,3450 8850,3000 9180,2420 9290,2050 9450,1500 9650,800 9950,0 10100,-800 10000,-1700 10200,-3000');
    const sihl = geo('4800,2000 5600,2150 6100,2350 6600,2750 7000,3000 7350,3180 7630,3450 7900,3720 8150,3950');
    const real = (n) => n[0] !== '~', mk = pr(pos), sp2 = pr(stop), mp = pr(me);
    const dots = names.filter(real).map((n) => ({ n, p: pr(xy(n)) })).filter((o) => o.p[0] > -9 && o.p[0] < W + 9 && o.p[1] > -9 && o.p[1] < H + 9)
      .map((o) => { const u = up.indexOf(o.n), on = u >= 0 && u <= away, mine = o.n === s.key; return { x: o.p[0], y: o.p[1], r: mine ? 7.5 : on ? 4 : 2.8, w: mine ? 4 : 2.2, s: mine || pale ? 'var(--ink)' : ln }; });
    const boxes = [[mk[0] - 20, mk[1] - 18, mk[0] + 20, mk[1] + 18], [mp[0] - 9, mp[1] - 9, mp[0] + 9, mp[1] + 9]], labels = [];
    const put = (n, p, mine) => {
      if (p[0] < 6 || p[0] > W - 6 || p[1] < 14 || p[1] > H - 8) return;
      const w = n.length * 6.6 + 4;
      for (const [dx, a] of [[13, 'start'], [-13, 'end']]) {
        const l = a === 'start' ? p[0] + dx : p[0] + dx - w, b = [l, p[1] - 9, l + w, p[1] + 9];
        if (l < 4 || l + w > W - 4 || boxes.some((o) => o[0] < b[2] && o[2] > b[0] && o[1] < b[3] && o[3] > b[1])) continue;
        boxes.push(b); labels.push({ x: p[0] + dx, y: p[1] + 4.5, a, t: n, w: mine ? 700 : 500, f: mine ? 'var(--ink)' : 'var(--mute)' }); return;
      }
    };
    put(plain(s.name), sp2, true); put('You', mp, true);
    if (up.length > 1) [j, j + 1, ...up.map((_, i) => i)].forEach((i) => { if (i > 0 && i < up.length && real(up[i]) && !labels.some((l) => l.t === up[i])) put(up[i], pr(xy(up[i])), false); });
    const big = line.length > 2 ? 40 : 28, vw = md === 'boat' ? 30 : big;
    const range = Math.max(T, walk * 60, 300) * 1.08, X = (t) => Math.round((306 - Math.min(1, t / range) * 214) * 10) / 10;
    const tot2 = Math.floor(T), slack = T - walk * 60, sm = Math.floor(slack / 60);
    const row = 'display:flex;align-items:center;gap:6px;font-weight:700;letter-spacing:-.015em;white-space:nowrap;line-height:1;';
    const V = slack < 0 ? ['You need ' + walk + ' min', 'Too soon', row + 'font-size:20px;height:36px;padding:0 10px;border-radius:9px;color:var(--mute);background:var(--ground);text-decoration:line-through;']
      : sm < 1 ? ['No time to lose', 'Leave now', row + 'font-size:22px;height:40px;padding:0 13px 0 10px;border-radius:10px;background:var(--ink);color:var(--on);']
      : [sm > 59 ? 'Leave at' : 'Leave in', sm > 59 ? this.hhmm(d.m + d.d - walk) : sm + ' min', row + 'font-size:30px;height:32px;'];
    const list = f.all.filter((x) => x.T < walk * 60).slice(-1).concat(f.ok).filter((x) => x.T < 36000 || x.key === d.key).slice(0, 3); if (!list.some((x) => x.key === d.key)) list[Math.min(2, list.length)] = d;
    const kind = nm(line), stopsTxt = away > 0 && up.length > 1 && md !== 'boat' ? `${away} stop${away > 1 ? 's' : ''} before yours` : '';
    return {
      v: {
        aria: `${kind} to ${c.to}`, plate: this.plate(line, 48), to: c.to, from: s.name, col, fg, ln, tk: pale ? 'var(--ink)' : ln, cs: pale ? 'var(--ink)' : 'var(--panel)', cw: pale ? 8.5 : 10, cl: pale ? 8.5 : 0, mark: md === 'boat' ? '' : line, kind,
        count: T >= 3600 ? this.hhmm(d.m + d.d) : Math.floor(tot2 / 60) + ':' + String(tot2 % 60).padStart(2, '0'),
        late: d.d > 0, plan: this.hhmm(d.m), exp: this.hhmm(d.m + d.d), status: d.d ? `${d.d} min late` : md === 'boat' || md === 'fun' ? 'as scheduled' : 'on time', stCls: d.d ? 'dl' : '',
        goLab: V[0], go: V[1], goCss: V[2], gi: { w: sm < 1 ? 16 : 19, h: sm < 1 ? 20 : 24 },
        where, age: md === 'boat' || md === 'fun' ? 'From the timetable' : stopsTxt || 'Live', race: `${kind} ${Math.floor(T / 60)} minutes from the stop, you ${walk} minutes`,
        next: list.map((x) => { const on = x.key === d.key, dead = x.T < walk * 60; return { on, t: x.T >= 3600 ? this.hhmm(x.m + x.d) : Math.floor(x.T / 60) + ' min', d: x.d ? '+' + x.d : '', dc: 'dl', plate: c.l.length > 1 ? this.plate(x.line, 22) : null, aria: `Follow the one in ${Math.floor(x.T / 60)} minutes`, pick: () => this.setState({ sel: { id: f.id, key: x.key } }),
          css: `height:46px;border-radius:12px;box-sizing:border-box;display:flex;align-items:center;justify-content:center;gap:7px;font-size:16px;font-weight:${on ? 700 : 600};${on ? 'box-shadow:inset 0 0 0 2.5px var(--ink);' : 'background:var(--ground);'}${dead ? 'color:var(--mute);text-decoration:line-through;' : ''}` }; })
      },
      m: { lake: path(lake) + 'Z', limmat: path(limmat), sihl: path(sihl), w1: Math.max(4, 62 * k), w2: Math.max(2.5, 30 * k), net: Object.keys(D.R).filter((n) => n !== line && n[0] !== 'B').map((n) => path(D.R[n].map(xy))).join(''), route: path(names.map(xy)),
        ahead: path([pos, ...up.slice(0, up.length > 1 ? j + 1 : 1).reverse().map(xy)]), walk: path([me, stop]), dots, labels, me: { x: mp[0], y: mp[1] }, veh: `translate(${mk[0]} ${mk[1]})`, vr: { x: -vw / 2, w: vw, r: md === 'bus' ? 14 : md === 'fun' ? 2 : 5 } },
      r: { ticks: up.map((n, i) => ({ n, t: cum[i] })).filter((o, i) => i > 0 && real(o.n) && o.t < range).map((o) => ({ x: X(o.t) })), you: X(walk * 60), go: `M${X(walk * 60)} 63H306`, veh: `translate(${X(T)} 22)`, t1: T >= 3600 ? '1 h +' : Math.floor(T / 60) + ' min', t2: walk + ' min' }
    };
  }
}
