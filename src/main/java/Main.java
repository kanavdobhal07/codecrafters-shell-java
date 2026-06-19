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
			}else if (twoParts[0].equals("type")){
				if (twoParts[1].equals("type")||twoParts[1].equals("echo")||twoParts[1].equals("exit")){
					System.out.println(twoParts[1]+" is a shell builtin");
				}else{
					System.out.println(twoParts[1]+" not found");
				}
			}
			else{
				System.out.println(S+": command not found");
			}
		}
	}
    }
}
