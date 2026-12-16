# Dritaret e klientit: cila klasë është cila pjesë

Në secilën foto, kutitë me ngjyra dhe numrat tregojnë pjesët e dritares. Poshtë fotos shkruan klasa ose metoda
përkatëse dhe çka bën ajo pjesë. Të gjitha klasat janë në `src/main/java/fshmn/kerkesat/client/gui/`.

| Foto | Dritarja | Klasa | Përdoruesi |
| --- | --- | --- | --- |
| `01-DritarjaHyrjes.png` | Kyçja | `DritarjaHyrjes` | të gjithë |
| `02-DritarjaKryesore-studenti.png` | Lista dhe detajet, butoni *Kërkesë e re* | `DritarjaKryesore`, `PaneliDetajeve` | `student1` |
| `03-DritarjaKryesore-admini-merr-ne-shqyrtim.png` | Kërkesa "E paraqitur", butoni *Merr në shqyrtim* | `DritarjaKryesore`, `PaneliDetajeve` | `admin1` |
| `04-DritarjaKryesore-admini-dergo-te-pergjegjesi.png` | Kërkesa "Në shqyrtim", butonat *Dërgo te përgjegjësi…* dhe *Kërko plotësim…* | `DritarjaKryesore`, `PaneliDetajeve` | `admin1` |
| `05-DritarjaKryesore-pergjegjesi.png` | Kërkesa "Te përgjegjësi", butonat *Aprovo…* dhe *Refuzo…* | `DritarjaKryesore`, `PaneliDetajeve` | `pergjegjes1` |
| `06-DialogKerkeseERe.png` | Formulari i kërkesës së re | `DialogKerkeseERe`, `PaneliDokumenteve` | `student1` |
| `07-DialogTeksti-aprovo.png` | Arsyetimi i vendimit | `DialogTeksti`, `DialogDergimi` | `pergjegjes1` |
| `08-DialogTeksti-gabim-nga-serveri.png` | Arsyetimi bosh, i refuzuar nga serveri | `DialogDergimi`, `Validimi` në server | `pergjegjes1` |
| `09-DialogNjoftimet.png` | Njoftimet | `DialogNjoftimet` | `student1` |

Të njëjtën dritare, `DritarjaKryesore`, e përdorin të tri rolet. Ndryshojnë vetëm butonat lart djathtas: i
vendos `PaneliDetajeve.shtoVeprimet()`, sipas rolit dhe statusit të kërkesës.

Fotot janë nxjerrë nga vetë programi, me një server të përkohshëm dhe kërkesa demo. Foto 08 tregon një gabim të
vërtetë: arsyetimi bosh u dërgua te serveri dhe serveri e refuzoi.
