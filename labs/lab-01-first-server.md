# Lab 1: Put your app on the internet by hand

**Goal:** open your Spring Boot app in a browser from a server you created, and have it restart by itself when it crashes.

Commands marked **laptop** run in PowerShell, in the folder that contains `pom.xml`. Commands marked **server** run after you connect with SSH.

## 1. Run it locally

**Laptop:**

```powershell
mvn package
java -jar target/app.jar
```

Open http://localhost:8080/api/info. Note the `host` value: it is your laptop's name. Stop the app with `Ctrl+C`.

## 2. Create and protect your AWS account

1. Sign up at https://aws.amazon.com/free and choose the **Free plan**. It doesn't charge you unless you upgrade to a paid plan. It ends after 6 months or when your credits run out. The credits are only for new AWS customers, so if you already have an account, normal prices may apply.
2. Turn on MFA for the root user: account menu (top right) → **Security credentials** → **Assign MFA device**.
3. Search for **Budgets** and create a monthly cost budget of $5 with an email alert.
4. Choose a region near you in the top right, such as **Mumbai (ap-south-1)**. Use the same one every time. Resources in one region don't show up in another.

## 3. Create the server

Search for **EC2** → **Launch instance**:

| Setting | Value | Why |
|---|---|---|
| Name | `notes-server` | |
| Image | Amazon Linux 2023 | The server's operating system |
| Instance type | `t3.micro` (check it says "Free tier eligible") | 1 GB of RAM is enough here |
| Key pair | Create new → `notes-key`, type RSA, format `.pem` | This file is your login. Keep it private |
| Firewall | Create security group, allow SSH from **My IP** | Only you can connect |

Launch it, open the instance, and copy its **Public IPv4 address**.

## 4. Send the jar and connect

**Laptop** (replace `YOUR_IP` each time):

```powershell
scp -i $HOME\Downloads\notes-key.pem target/app.jar ec2-user@YOUR_IP:app.jar
```

```powershell
ssh -i $HOME\Downloads\notes-key.pem ec2-user@YOUR_IP
```

Type `yes` the first time it asks. If you get `UNPROTECTED PRIVATE KEY FILE`, run this and try again:

```powershell
icacls $HOME\Downloads\notes-key.pem /inheritance:r /grant:r "${env:USERNAME}:R"
```

## 5. Run the app

**Server:**

```bash
java -version
```

It fails, because a new server has almost nothing installed. Install Java and start the app:

```bash
sudo dnf install -y java-21-amazon-corretto-headless
java -jar app.jar
```

Now open `http://YOUR_IP:8080/api/info` in your browser.

**It will time out. Before reading on, work out why.** The app is running, so what is between you and it?

<br>

The security group only allows port 22 (SSH). In the EC2 console: your instance → **Security** tab → click the security group → **Edit inbound rules** → add **Custom TCP**, port `8080`, source **My IP**.

Refresh the browser. The `host` value is now an AWS machine. Your app is running in the cloud.

## 6. Break it: close the terminal

Close the SSH window and refresh the browser. The app is dead, because it belonged to your login session. A real server needs something that keeps the app running, and on Linux that is **systemd**.

Connect again, then create a service. **Server:**

```bash
sudo nano /etc/systemd/system/notes.service
```

Type this in, then save with `Ctrl+O`, `Enter`, and exit with `Ctrl+X`:

```ini
[Unit]
Description=Notes app
After=network-online.target
Wants=network-online.target

[Service]
User=ec2-user
Environment=APP_VERSION=1.0.1
ExecStart=/usr/bin/java -jar /home/ec2-user/app.jar
Restart=always
RestartSec=3

[Install]
WantedBy=multi-user.target
```

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now notes
systemctl status notes
```

Close SSH and refresh the browser. It still works, and `version` is now `1.0.1`. You changed the app's configuration without rebuilding the jar.

## 7. Break it three more ways

Guess the result before each one.

**a) Kill the app.** Save a note from your **laptop**:

```powershell
Invoke-RestMethod -Method Post -Uri http://YOUR_IP:8080/api/notes -ContentType application/json -Body '{"text":"my first cloud note"}'
```

Then on the **server**:

```bash
sudo systemctl kill -s SIGKILL notes
journalctl -u notes -f
```

Watch it come back, then press `Ctrl+C` to stop watching. Open `/api/notes`. What happened to your note?

**b) Remove the port 8080 rule** from the security group and refresh. Is the error a timeout or "connection refused"? Put the rule back.

**c) Stop the instance** in the console (not terminate), then start it again. Does the old address still work? Does the app start without you?

## 8. Clean up

EC2 → select the instance → **Instance state** → **Terminate**. Keep the key file and the security group for Lab 2.

## Check yourself

Answer these in your own words and send them to me. I'll tell you what you missed, and then we start Lab 2.

1. What does a security group do, and how does a blocked port look different from an app that isn't running?
2. Why did the app die when you closed SSH, and what did systemd change?
3. Why did your note disappear?
4. Suppose you had to set up 10 of these servers. Which steps would hurt most?
