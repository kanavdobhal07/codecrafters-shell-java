import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
	Scanner sc = new Scanner(System.in);
	while (true) {
		System.out.print("$ ");
		String S = sc.next();
		if (S.equals("exit")){return;}
        	System.out.println(S+": command not found");
	}
    }
}
