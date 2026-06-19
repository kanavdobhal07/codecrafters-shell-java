import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
	Scanner sc = new Scanner(System.in);
	while (true) {
		System.out.print("$ ");
		String S = sc.nextLine();
		if (S.equals("exit")){return;}
		else{
			String[] twoParts = S.split(" ", 2);
			if (twoParts[0].equals("echo")) {
				System.out.println(twoParts[1]);
			}
			else{
				System.out.println(S+": command not found");
			}
		}
	}
    }
}
